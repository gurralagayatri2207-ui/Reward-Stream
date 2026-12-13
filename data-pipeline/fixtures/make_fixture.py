"""Deterministic generator for the committed demo fixture (fake data only; no real card numbers)."""
import csv
import random

COLS = ["trans_date_trans_time", "cc_num", "merchant", "category", "amt", "trans_num", "is_fraud"]
CATS = ["grocery_pos", "grocery_net", "food_dining", "gas_transport", "travel", "shopping_net", "entertainment"]
MERCHANTS = ["fraud_Acme Market", "fraud_Blue Fork Cafe", "fraud_Northwind Fuel", "fraud_Skyline Air", "fraud_Corner Shop"]
CARDS = ["4000000000000001", "4000000000000002", "4000000000000003"]


def main(path="demo_transactions.csv"):
    rnd = random.Random(42)
    with open(path, "w", newline="", encoding="utf-8") as fh:
        w = csv.writer(fh)
        w.writerow(COLS)
        for i in range(30):
            w.writerow([f"2026-01-{1 + i % 28:02d} {8 + i % 12:02d}:{(i * 7) % 60:02d}:00",
                        CARDS[i % 3], rnd.choice(MERCHANTS), rnd.choice(CATS),
                        f"{rnd.randint(500, 25000) / 100:.2f}", f"demo-{i:04d}", 0])


if __name__ == "__main__":
    main()
