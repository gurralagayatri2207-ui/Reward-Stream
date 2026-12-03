"""Deterministic HMAC pseudonymization. The raw card number is never stored or logged."""
import hashlib
import hmac
import os

SECRET_ENV = "PSEUDONYM_HMAC_SECRET"


class MissingSecretError(RuntimeError):
    pass


def load_secret(env: dict | None = None) -> bytes:
    value = (env if env is not None else os.environ).get(SECRET_ENV, "")
    if len(value) < 8 or value.startswith("CHANGE_ME"):
        raise MissingSecretError(f"set {SECRET_ENV} to a real secret (min 8 chars); never hardcode it")
    return value.encode("utf-8")


def customer_id(cc_num: str, secret: bytes) -> str:
    digest = hmac.new(secret, f"customer:{cc_num.strip()}".encode(), hashlib.sha256).hexdigest()
    return "cus_" + digest[:24]


def merchant_id(name: str, secret: bytes) -> str:
    digest = hmac.new(secret, f"merchant:{normalize_merchant(name)}".encode(), hashlib.sha256).hexdigest()
    return "mer_" + digest[:16]


def normalize_merchant(name: str) -> str:
    cleaned = " ".join(name.strip().split())
    if cleaned.lower().startswith("fraud_"):  # Sparkov prefixes merchant names with "fraud_"
        cleaned = cleaned[len("fraud_"):]
    return cleaned
