import json
from collections import Counter
from dataclasses import dataclass, field


@dataclass
class ImportReport:
    source: str
    accepted: int = 0
    skipped_duplicates: int = 0
    invalid: int = 0
    invalid_reasons: Counter = field(default_factory=Counter)
    unknown_categories: Counter = field(default_factory=Counter)

    def to_dict(self) -> dict:
        return {
            "source": self.source,
            "accepted": self.accepted,
            "skippedDuplicates": self.skipped_duplicates,
            "invalid": self.invalid,
            "invalidReasons": dict(self.invalid_reasons),
            "unknownCategories": dict(self.unknown_categories),
        }

    def write(self, path: str) -> None:
        with open(path, "w", encoding="utf-8") as fh:
            json.dump(self.to_dict(), fh, indent=2, sort_keys=True)
