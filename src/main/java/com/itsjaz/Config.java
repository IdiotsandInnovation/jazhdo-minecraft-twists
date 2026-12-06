package com.itsjaz;

import net.neoforged.neoforge.common.ModConfigSpec;

public class Config {
    public enum Goal {
        DIAMONDS,
        GAME_END
    };
    public enum WinText {
        CHALLENGE_COMPLETED("Challenge Complete!", false),
        GAME_WON("Game Won!", false),
        SUCCESS("Success!", true),
        GOOD_JOB("Good Job!", false),
        CONGRATULATIONS("Congratulations!", true);

        private String text;
        private boolean secondary;

        WinText(String text, boolean secondary) {
            this.text = text;
            this.secondary = secondary;
        }

        public String getText() {
            return text;
        }

        public String getSecondary() {
            return secondary ? "You've completed the challenge" : null;
        }
    }
    public enum ForbiddenColor {
        RED, BLUE, GREEN, YELLOW, WHITE, BLACK, PURPLE, ORANGE, PINK, CYAN, BROWN, GRAY
    }
    public enum ForbiddenControl {
        JUMP, SNEAK, SPRINT, SWIM, ATTACK, USE, DROP
    }
    public enum MorphMob {
        PIG, COW, SHEEP, CHICKEN, WOLF, CAT, FOX, RABBIT, ZOMBIE, SKELETON, CREEPER, SPIDER
    }
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    static {
        BUILDER.translation("minecrafttwists.configuration.twists").push("twists");
    }
    
    public static final ModConfigSpec.BooleanValue RANDOM_CHUNKS = BUILDER.translation("minecrafttwists.configuration.twists.random_chunks").define("random_chunks", false);
    public static final ModConfigSpec.BooleanValue SINGLE_CRAFTING_RECIPES = BUILDER.translation("minecrafttwists.configuration.twists.single_crafting_recipes").define("single_crafting_recipes", false);
    public static final ModConfigSpec.BooleanValue FLOOR_IS_HELD_BLOCK = BUILDER.translation("minecrafttwists.configuration.twists.floor_is_held_block").define("floor_is_held_block", false);
    public static final ModConfigSpec.BooleanValue WALKING_ENCHANTS_ITEMS = BUILDER.translation("minecrafttwists.configuration.twists.walking_enchants_items").define("walking_enchants_items", false);
    public static final ModConfigSpec.BooleanValue PLACED_BLOCK_REPLACES_CHUNK = BUILDER.translation("minecrafttwists.configuration.twists.placed_block_replaces_chunk").define("placed_block_replaces_chunk", false);
    public static final ModConfigSpec.BooleanValue STEP_ON_A_LETTER = BUILDER.translation("minecrafttwists.configuration.twists.step_on_a_letter").define("step_on_a_letter", false);
    public static final ModConfigSpec.BooleanValue BLOCK_TRAIL = BUILDER.translation("minecrafttwists.configuration.twists.block_trail").define("block_trail", false);
    public static final ModConfigSpec.BooleanValue INVENTORY_SHUFFLE = BUILDER.translation("minecrafttwists.configuration.twists.inventory_shuffle").define("inventory_shuffle", false);
    public static final ModConfigSpec.BooleanValue RANDOM_ITEM_GIFT = BUILDER.translation("minecrafttwists.configuration.twists.random_item_gift").define("random_item_gift", false);
    public static final ModConfigSpec.BooleanValue CANT_TOUCH_COLOR = BUILDER.translation("minecrafttwists.configuration.twists.cant_touch_color").define("cant_touch_color", false);
    public static final ModConfigSpec.ConfigValue<ForbiddenColor> FORBIDDEN_COLOR = BUILDER.translation("minecrafttwists.configuration.twists.forbidden_color").defineEnum("forbidden_color", ForbiddenColor.RED);
    public static final ModConfigSpec.BooleanValue PLAYER_SIZE_ENABLED = BUILDER.translation("minecrafttwists.configuration.twists.player_size_enabled").define("player_size_enabled", false);
    public static final ModConfigSpec.DoubleValue PLAYER_SIZE = BUILDER.translation("minecrafttwists.configuration.twists.player_size").defineInRange("player_size", 1.0, 0.25, 4.0);
    public static final ModConfigSpec.BooleanValue CAN_MORPH = BUILDER.translation("minecrafttwists.configuration.twists.can_morph").define("can_morph", false);
    public static final ModConfigSpec.BooleanValue MORPH_INTO_KILLED = BUILDER.translation("minecrafttwists.configuration.twists.morph_into_killed").define("morph_into_killed", false);
    public static final ModConfigSpec.ConfigValue<MorphMob> MORPH_MOB = BUILDER.translation("minecrafttwists.configuration.twists.morph_mob").defineEnum("morph_mob", MorphMob.PIG);
    public static final ModConfigSpec.BooleanValue CANT_CONTROL = BUILDER.translation("minecrafttwists.configuration.twists.cant_control").define("cant_control", false);
    public static final ModConfigSpec.ConfigValue<ForbiddenControl> FORBIDDEN_CONTROL = BUILDER.translation("minecrafttwists.configuration.twists.forbidden_control").defineEnum("forbidden_control", ForbiddenControl.JUMP);
    public static final ModConfigSpec.BooleanValue RANDOM_DROPS = BUILDER.translation("minecrafttwists.configuration.twists.random_drops").define("random_drops", false);

    static {
        BUILDER.pop();
        BUILDER.translation("minecrafttwists.configuration.goal").push("goal");
    }

    public static final ModConfigSpec.ConfigValue<Goal> GOAL = BUILDER.translation("minecrafttwists.configuration.goal.goal").defineEnum("goal", Goal.DIAMONDS);
    public static final ModConfigSpec.EnumValue<WinText> WIN_TEXT = BUILDER.translation("minecrafttwists.configuration.goal.win_text").defineEnum("win_text", WinText.CHALLENGE_COMPLETED);

    static {
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();
}
