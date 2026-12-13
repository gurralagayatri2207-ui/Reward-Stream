"""Stream a Sparkov CSV in bounded batches into clean JSONL + quarantine + import report."""
import argparse
import csv
import json
import os
import sys

from .pseudonymize import load_secret
from .reports import ImportReport
from .validate import check_header, clean_row


def preprocess(src: str, out_clean: str, out_quarantine: str, secret: bytes,
               limit: int | None = None, batch_size: int = 5000) -> ImportReport:
    report = ImportReport(source=os.path.basename(src))
    seen: set[str] = set()
    with open(src, newline="", encoding="utf-8") as fh, \
            open(out_clean, "w", encoding="utf-8") as clean_fh, \
            open(out_quarantine, "w", encoding="utf-8") as bad_fh:
        reader = csv.DictReader(fh)
        check_header(reader.fieldnames)
        batch: list[str] = []
        for line_no, row in enumerate(reader, start=2):
            if limit is not None and report.accepted >= limit:
                break
            record, reason = clean_row(row, secret)
            if record is None:
                report.invalid += 1
                report.invalid_reasons[reason] += 1
                # Quarantine stores line number + reason only: no card number or personal data.
                bad_fh.write(json.dumps({"line": line_no, "reason": reason}) + "\n")
                continue
            if record["externalTransactionId"] in seen:
                report.skipped_duplicates += 1
                continue
            seen.add(record["externalTransactionId"])
            if not record["categoryKnown"]:
                report.unknown_categories[record["sourceCategory"]] += 1
            batch.append(json.dumps(record, sort_keys=True))
            report.accepted += 1
            if len(batch) >= batch_size:
                clean_fh.write("\n".join(batch) + "\n")
                batch.clear()
        if batch:
            clean_fh.write("\n".join(batch) + "\n")
    return report


def main(argv=None) -> int:
    p = argparse.ArgumentParser(description="Preprocess a Sparkov CSV for RewardStream")
    p.add_argument("--input", required=True)
    p.add_argument("--out-dir", required=True)
    p.add_argument("--limit", type=int)
    args = p.parse_args(argv)
    os.makedirs(args.out_dir, exist_ok=True)
    report = preprocess(args.input, os.path.join(args.out_dir, "transactions.jsonl"),
                        os.path.join(args.out_dir, "quarantine.jsonl"), load_secret(), args.limit)
    report.write(os.path.join(args.out_dir, "import_report.json"))
    print(json.dumps(report.to_dict(), indent=2, sort_keys=True))
    return 0


if __name__ == "__main__":
    sys.exit(main())
