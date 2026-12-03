package com.rewardstream.rewards.rules;

import java.util.Locale;
import java.util.Map;

/** Explicit mapping from Sparkov source categories to rewards categories. */
public final class CategoryMapper {

    public record Mapping(RewardCategory category, boolean known) { }

    private static final Map<String, RewardCategory> SOURCE_TO_REWARD = Map.ofEntries(
            Map.entry("grocery_pos", RewardCategory.GROCERY),
            Map.entry("grocery_net", RewardCategory.GROCERY),
            Map.entry("food_dining", RewardCategory.DINING),
            Map.entry("travel", RewardCategory.TRAVEL),
            Map.entry("gas_transport", RewardCategory.FUEL),
            // Source categories deliberately mapped to the default rate:
            Map.entry("entertainment", RewardCategory.OTHER),
            Map.entry("health_fitness", RewardCategory.OTHER),
            Map.entry("home", RewardCategory.OTHER),
            Map.entry("kids_pets", RewardCategory.OTHER),
            Map.entry("misc_net", RewardCategory.OTHER),
            Map.entry("misc_pos", RewardCategory.OTHER),
            Map.entry("personal_care", RewardCategory.OTHER),
            Map.entry("shopping_net", RewardCategory.OTHER),
            Map.entry("shopping_pos", RewardCategory.OTHER));

    private CategoryMapper() { }

    /** Unknown or blank categories map to OTHER with known=false so callers can log or report them. */
    public static Mapping map(String sourceCategory) {
        if (sourceCategory == null || sourceCategory.isBlank()) {
            return new Mapping(RewardCategory.OTHER, false);
        }
        String key = sourceCategory.trim().toLowerCase(Locale.ROOT);
        RewardCategory mapped = SOURCE_TO_REWARD.get(key);
        if (mapped != null) {
            return new Mapping(mapped, true);
        }
        // Already a rewards category name (e.g. API callers using GROCERY directly).
        try {
            return new Mapping(RewardCategory.valueOf(key.toUpperCase(Locale.ROOT)), true);
        } catch (IllegalArgumentException e) {
            return new Mapping(RewardCategory.OTHER, false);
        }
    }
}
