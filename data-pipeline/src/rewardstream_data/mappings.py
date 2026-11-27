"""Explicit Sparkov category -> RewardStream category table (mirrors the Java CategoryMapper)."""

SOURCE_TO_REWARD = {
    "grocery_pos": "GROCERY",
    "grocery_net": "GROCERY",
    "food_dining": "DINING",
    "travel": "TRAVEL",
    "gas_transport": "FUEL",
    "entertainment": "OTHER",
    "health_fitness": "OTHER",
    "home": "OTHER",
    "kids_pets": "OTHER",
    "misc_net": "OTHER",
    "misc_pos": "OTHER",
    "personal_care": "OTHER",
    "shopping_net": "OTHER",
    "shopping_pos": "OTHER",
}


def map_category(source: str | None) -> tuple[str, bool]:
    """Return (rewards category, known). Unknown categories fall back to OTHER and are reported."""
    key = (source or "").strip().lower()
    if key in SOURCE_TO_REWARD:
        return SOURCE_TO_REWARD[key], True
    return "OTHER", False
