import csv
import json
import os

import pytest

from rewardstream_data import pseudonymize
from rewardstream_data.mappings import map_category
from rewardstream_data.preprocess import preprocess
from rewardstream_data.validate import SchemaError, check_header, clean_row

SECRET = b"unit-test-secret"
FIXTURE = os.path.join(os.path.dirname(__file__), "..", "fixtures", "demo_transactions.csv")
HEADER = ["trans_date_trans_time", "cc_num", "merchant", "category", "amt", "trans_num", "is_fraud"]


def row(**kw):
    base = {"trans_date_trans_time": "2026-01-05 10:00:00", "cc_num": "4111111111111111",
            "merchant": "fraud_Acme Market", "category": "grocery_pos", "amt": "125.50",
            "trans_num": "t-1", "is_fraud": "1"}
    base.update(kw)
    return base


def test_category_mapping_and_unknown_flag():
    assert map_category("food_dining") == ("DINING", True)
    assert map_category("gas_transport") == ("FUEL", True)
    assert map_category("space_tourism") == ("OTHER", False)


def test_pseudonym_is_deterministic_and_secret_dependent():
    a = pseudonymize.customer_id("4111111111111111", SECRET)
    assert a == pseudonymize.customer_id("4111111111111111", SECRET)
    assert a != pseudonymize.customer_id("4111111111111111", b"other-secret")
    assert "4111" not in a


def test_secret_must_come_from_env_not_default():
    with pytest.raises(pseudonymize.MissingSecretError):
        pseudonymize.load_secret({})
    with pytest.raises(pseudonymize.MissingSecretError):
        pseudonymize.load_secret({"PSEUDONYM_HMAC_SECRET": "CHANGE_ME_RANDOM"})
    with pytest.raises(pseudonymize.MissingSecretError):
        pseudonymize.load_secret({"PSEUDONYM_HMAC_SECRET": "x" * 31})
    key = os.urandom(32).hex()
    assert pseudonymize.load_secret({"PSEUDONYM_HMAC_SECRET": key}) == key.encode()


def test_clean_row_drops_card_number_and_fraud_flag():
    rec, reason = clean_row(row(), SECRET)
    assert reason is None
    blob = json.dumps(rec)
    assert "4111111111111111" not in blob
    assert "is_fraud" not in rec and "isFraud" not in rec
    assert rec["amount"] == "125.50" and rec["currency"] == "USD" and rec["category"] == "GROCERY"
    assert rec["merchantName"] == "Acme Market"


@pytest.mark.parametrize("bad,reason", [
    ({"amt": "abc"}, "bad_amount"),
    ({"amt": "-5"}, "amount_out_of_range"),
    ({"amt": "0"}, "amount_out_of_range"),
    ({"amt": "NaN"}, "amount_out_of_range"),
    ({"trans_date_trans_time": "yesterday"}, "bad_timestamp"),
    ({"trans_num": ""}, "missing_identifier"),
])
def test_invalid_rows_are_rejected(bad, reason):
    rec, got = clean_row(row(**bad), SECRET)
    assert rec is None and got == reason


def test_header_validation():
    check_header(HEADER)
    with pytest.raises(SchemaError):
        check_header(["amt", "trans_num"])


def test_fixture_end_to_end_report(tmp_path):
    report = preprocess(FIXTURE, str(tmp_path / "c.jsonl"), str(tmp_path / "q.jsonl"), SECRET)
    assert report.accepted == 30 and report.invalid == 0 and report.skipped_duplicates == 0
    lines = (tmp_path / "c.jsonl").read_text().splitlines()
    assert len(lines) == 30
    assert "4000000000000001" not in (tmp_path / "c.jsonl").read_text()


def test_duplicates_and_invalid_are_counted_and_quarantine_has_no_pii(tmp_path):
    src = tmp_path / "in.csv"
    with open(src, "w", newline="") as fh:
        w = csv.DictWriter(fh, fieldnames=HEADER)
        w.writeheader()
        w.writerow(row(trans_num="a"))
        w.writerow(row(trans_num="a"))                 # duplicate transaction id
        w.writerow(row(trans_num="b", amt="oops"))     # invalid
        w.writerow(row(trans_num="c", category="weird_cat"))
    report = preprocess(str(src), str(tmp_path / "c.jsonl"), str(tmp_path / "q.jsonl"), SECRET)
    assert (report.accepted, report.skipped_duplicates, report.invalid) == (2, 1, 1)
    assert report.unknown_categories == {"weird_cat": 1}
    quarantine = (tmp_path / "q.jsonl").read_text()
    assert "4111111111111111" not in quarantine and "bad_amount" in quarantine


def test_limit_and_small_batches(tmp_path):
    report = preprocess(FIXTURE, str(tmp_path / "c.jsonl"), str(tmp_path / "q.jsonl"), SECRET,
                        limit=7, batch_size=3)
    assert report.accepted == 7
    assert len((tmp_path / "c.jsonl").read_text().splitlines()) == 7
