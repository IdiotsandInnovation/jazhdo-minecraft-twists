package com.itsjaz;

import net.neoforged.neoforge.common.ModConfigSpec;

// An example config class. This is not required, but it's a good idea to have one to keep your config organized.
// Demonstrates how to use Neo's config APIs
public class Config {
    public enum Goal {
        DIAMONDS,
        GAME_END
    };
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    
    public static final ModConfigSpec.BooleanValue RANDOM_CHUNKS = BUILDER.define("twists.random_chunks", false);
    public static final ModConfigSpec.BooleanValue SINGLE_CRAFTING_RECIPES = BUILDER.define("twists.single_crafting_recipes", false);
    public static final ModConfigSpec.BooleanValue FLOOR_IS_HELD_BLOCK = BUILDER.define("twists.floor_is_held_block", false);
    public static final ModConfigSpec.BooleanValue WALKING_ENCHANTS_ITEMS = BUILDER.define("twists.walking_enchants_items", false);

    public static final ModConfigSpec.ConfigValue<Goal> GOAL = BUILDER.defineEnum("goal", Goal.DIAMONDS);

    public static final ModConfigSpec SPEC = BUILDER.build();
}
