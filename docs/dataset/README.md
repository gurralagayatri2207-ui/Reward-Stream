# Dataset
Sparkov synthetic credit card transactions: https://www.kaggle.com/datasets/kartik2112/fraud-detection (`fraudTrain.csv`, `fraudTest.csv`). Check the license on the Kaggle page before redistribution; the files are not committed.
Download with your own Kaggle credentials into `data/raw/` (git-ignored), then run the preprocess CLI. Without Kaggle access use `data-pipeline/fixtures/demo_transactions.csv` (synthetic, 30 rows).
Preprocessing drops `cc_num` (replaced by an HMAC pseudonym), drops `is_fraud` from the replay stream, rejects bad timestamps and amounts into a quarantine file with line numbers only, and writes `import_report.json`.
Category table: `data-pipeline/src/rewardstream_data/mappings.py`. Unknown categories map to OTHER (1 point per USD) and are listed in the report.
