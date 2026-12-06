package com.itsjaz.fabric;

import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class MinecraftTwistsConfigScreen extends Screen {
    private final Screen parent;
    private OptionList optionList;

    public MinecraftTwistsConfigScreen(Screen parent) {
        super(Component.literal("Minecraft Twists"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int footerHeight = 32;
        int listTop = 8;
        int listBottom = this.height - footerHeight;

        this.optionList = new OptionList(this.minecraft, this.width, listBottom - listTop, listTop, 24);
        this.optionList.setX(0);

        int buttonWidth = 220;
        int left = (this.width - buttonWidth) / 2;

        for (String key : MinecraftTwistsConfig.TWISTS) {
            String initialLabel = getLabel(key) + ": " + (MinecraftTwistsConfig.get(key) ? "ON" : "OFF");
            this.optionList.addOption(new OptionEntry(Button.builder(Component.literal(initialLabel), button -> {
                boolean enabled = !MinecraftTwistsConfig.get(key);
                MinecraftTwistsConfig.set(key, enabled);
                button.setMessage(Component.literal(getLabel(key) + ": " + (enabled ? "ON" : "OFF")));
            }).size(buttonWidth, 20).build()));
        }

        this.optionList.addOption(new OptionEntry(Button.builder(
                Component.literal("Forbidden color: " + MinecraftTwistsConfig.getString("forbidden_color", "OFF")),
                button -> cycleString(button, "forbidden_color", "OFF",
                        "OFF", "RED", "BLUE", "GREEN", "YELLOW", "WHITE", "BLACK", "PURPLE", "ORANGE", "PINK", "CYAN", "BROWN", "GRAY")
        ).size(buttonWidth, 20).build()));

        this.optionList.addOption(new OptionEntry(Button.builder(
                Component.literal(MinecraftTwistsConfig.getDouble("player_size", -1.0) < 0
                        ? "Player size: OFF"
                        : "Player size: " + MinecraftTwistsConfig.getDouble("player_size", 1.0) + "x"),
                button -> cycleDouble(button)
        ).size(buttonWidth, 20).build()));

        this.optionList.addOption(new OptionEntry(Button.builder(
                Component.literal("Morph mob: " + MinecraftTwistsConfig.getString("morph_mob", "OFF")),
                button -> cycleString(button, "morph_mob", "OFF",
                        "OFF", "PIG", "COW", "SHEEP", "CHICKEN", "WOLF", "CAT", "FOX", "RABBIT", "ZOMBIE", "SKELETON", "CREEPER", "SPIDER")
        ).size(buttonWidth, 20).build()));

        this.optionList.addOption(new OptionEntry(Button.builder(
                Component.literal("Forbidden control: " + MinecraftTwistsConfig.getString("forbidden_control", "OFF")),
                button -> cycleString(button, "forbidden_control", "OFF",
                        "OFF", "JUMP", "SNEAK", "SPRINT", "SWIM", "ATTACK", "USE", "DROP")
        ).size(buttonWidth, 20).build()));

        this.addRenderableWidget(this.optionList);
        this.addRenderableWidget(Button.builder(Component.literal("Done"), button ->
            this.minecraft.gui.setScreen(parent)
        ).pos(left, this.height - 26).size(buttonWidth, 20).build());
    }

    private void cycleString(Button button, String key, String defaultValue, String... choices) {
        String current = MinecraftTwistsConfig.getString(key, defaultValue);
        int currentIndex = 0;
        for (int index = 0; index < choices.length; index++) {
            if (choices[index].equals(current)) {
                currentIndex = index;
                break;
            }
        }
        String next = choices[(currentIndex + 1) % choices.length];
        MinecraftTwistsConfig.setString(key, next);
        if ("forbidden_color".equals(key)) {
            MinecraftTwistsConfig.set("cant_touch_color", !"OFF".equals(next));
        } else if ("morph_mob".equals(key)) {
            MinecraftTwistsConfig.set("can_morph", !"OFF".equals(next));
        } else if ("forbidden_control".equals(key)) {
            MinecraftTwistsConfig.set("cant_control", !"OFF".equals(next));
        }
        button.setMessage(Component.literal(getChoiceLabel(key) + next));
    }

    private void cycleDouble(Button button) {
        double[] choices = {-1.0, 0.25, 0.5, 0.75, 1.0, 1.25, 1.5, 2.0, 3.0, 4.0};
        double current = MinecraftTwistsConfig.getDouble("player_size", -1.0);
        int nextIndex = 0;
        for (int index = 0; index < choices.length; index++) {
            if (Math.abs(choices[index] - current) < 0.001) {
                nextIndex = (index + 1) % choices.length;
                break;
            }
        }
        MinecraftTwistsConfig.setDouble("player_size", choices[nextIndex]);
        boolean enabled = choices[nextIndex] > 0;
        MinecraftTwistsConfig.set("player_size_enabled", enabled);
        button.setMessage(Component.literal(enabled
                ? "Player size: " + choices[nextIndex] + "x"
                : "Player size: OFF"));
    }

    private static String getChoiceLabel(String key) {
        return switch (key) {
            case "forbidden_color" -> "Forbidden color: ";
            case "morph_mob" -> "Morph mob: ";
            case "forbidden_control" -> "Forbidden control: ";
            default -> key + ": ";
        };
    }

    private static String getLabel(String key) {
        return switch (key) {
            case "random_chunks" -> "Random Chunks";
            case "single_crafting_recipes" -> "Single-Use Crafting Recipes";
            case "floor_is_held_block" -> "Floor is Held Block";
            case "walking_enchants_items" -> "Walking Enchants Items";
            case "placed_block_replaces_chunk" -> "Placed Blocks Replace Chunks";
            case "step_on_a_letter" -> "Step on a Letter";
            case "block_trail" -> "Random Block Trail";
            case "inventory_shuffle" -> "Inventory Shuffle";
            case "random_item_gift" -> "Random Item Gifts";
            case "morph_into_killed" -> "Morph into Mobs I Kill";
            case "cant_touch_color" -> "Can't Touch the Color";
            case "player_size_enabled" -> "Player Size";
            case "can_morph" -> "Can Morph into Mobs";
            case "cant_control" -> "Can't Use a Control";
            case "random_drops" -> "Random Drops";
            default -> key;
        };
    }

    private final class OptionList extends ContainerObjectSelectionList<OptionEntry> {
        private OptionList(net.minecraft.client.Minecraft minecraft, int width, int height, int y, int itemHeight) {
            super(minecraft, width, height, y, itemHeight);
        }

        @Override
        public int getRowWidth() {
            return 220;
        }

        public void addOption(OptionEntry entry) {
            this.addEntry(entry);
        }
    }

    private final class OptionEntry extends ContainerObjectSelectionList.Entry<OptionEntry> {
        private final Button button;

        private OptionEntry(Button button) {
            this.button = button;
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float delta) {
            int x = this.getContentXMiddle() - this.button.getWidth() / 2;
            int y = this.getContentY();
            this.button.setPosition(x, y);
            this.button.extractRenderState(graphics, mouseX, mouseY, delta);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of(this.button);
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of(this.button);
        }

        @Override
        public void visitWidgets(java.util.function.Consumer<AbstractWidget> consumer) {
            consumer.accept(this.button);
        }
    }
}
