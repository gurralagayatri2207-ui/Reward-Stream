"""Schema and record validation. Returns a clean record or a rejection reason, never raises per row."""
from datetime import datetime, timezone
from decimal import Decimal, InvalidOperation

from .mappings import map_category
from .pseudonymize import customer_id, merchant_id, normalize_merchant

REQUIRED_COLUMNS = {"trans_date_trans_time", "cc_num", "merchant", "category", "amt", "trans_num"}
MAX_AMOUNT = Decimal("1000000")


class SchemaError(ValueError):
    pass


def check_header(columns) -> None:
    missing = REQUIRED_COLUMNS - set(columns or [])
    if missing:
        raise SchemaError("missing required columns: " + ", ".join(sorted(missing)))


def parse_timestamp(raw: str) -> datetime:
    return datetime.strptime(raw.strip(), "%Y-%m-%d %H:%M:%S").replace(tzinfo=timezone.utc)


def clean_row(row: dict, secret: bytes):
    """Return (clean_record, None) or (None, reason). The is_fraud flag is NOT copied here."""
    try:
        occurred = parse_timestamp(row.get("trans_date_trans_time") or "")
    except ValueError:
        return None, "bad_timestamp"
    try:
        amount = Decimal((row.get("amt") or "").strip())
    except InvalidOperation:
        return None, "bad_amount"
    if not amount.is_finite() or amount <= 0 or amount > MAX_AMOUNT:
        return None, "amount_out_of_range"
    amount = amount.quantize(Decimal("0.01"))
    if amount <= 0:
        return None, "amount_out_of_range"
    trans_num = (row.get("trans_num") or "").strip()
    cc = (row.get("cc_num") or "").strip()
    merchant = normalize_merchant(row.get("merchant") or "")
    if not trans_num or not cc or not merchant:
        return None, "missing_identifier"
    category, known = map_category(row.get("category"))
    return {
        "externalTransactionId": trans_num,
        "customerId": customer_id(cc, secret),
        "merchantId": merchant_id(merchant, secret),
        "merchantName": merchant,
        "amount": str(amount),
        "currency": "USD",
        "category": category,
        "sourceCategory": (row.get("category") or "").strip().lower(),
        "categoryKnown": known,
        "occurredAt": occurred.strftime("%Y-%m-%dT%H:%M:%SZ"),
    }, None
