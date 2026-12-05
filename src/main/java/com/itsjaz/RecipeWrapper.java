package com.itsjaz;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public class RecipeWrapper implements CraftingRecipe {
    private final CraftingRecipe oldRecipe;

    public RecipeWrapper(CraftingRecipe oldRecipe) {
        this.oldRecipe = oldRecipe;
    }

    @Override
    public ItemStack assemble(CraftingInput arg0) {
        return oldRecipe.assemble(arg0);
    }

    @Override
    public String group() {
        return oldRecipe.group();
    }

    @Override
    public boolean matches(CraftingInput arg0, Level arg1) {
        if (!oldRecipe.matches(arg0, arg1)) return false;
        if (Config.SINGLE_CRAFTING_RECIPES.isFalse()) return true;

        Main.LOGGER.info("Single Crafting twist on & checking: ");

        List<? extends Player> potentialPlayers = arg1.players().stream().filter((Player p) -> {
            if (p.containerMenu instanceof CraftingMenu craftingMenu) return CraftingInput.of(craftingMenu.getGridWidth(), craftingMenu.getGridHeight(), craftingMenu.getItems().subList(1, craftingMenu.getGridHeight() * craftingMenu.getGridWidth() + 1)).equals(arg0);
            return p.inventoryMenu.getCraftSlots().asCraftInput().equals(arg0);
        }).toList();
        if (potentialPlayers.isEmpty()) {
            Main.LOGGER.info("Potential Players is empty.");
            return false;
        }
        if (potentialPlayers.size() > 1) Main.LOGGER.warn("Multiple people are crafting for a single item. Choosing {}.", potentialPlayers.getFirst().getName().getString());
        Main.LOGGER.info("Result: {}", Boolean.toString(!(potentialPlayers.getFirst().getData(EventListener.PLAYER_USED_RECIPES).contains(BuiltInRegistries.ITEM.getKey(assemble(arg0).getItem()).toString()))));
        return !(potentialPlayers.getFirst().getData(EventListener.PLAYER_USED_RECIPES).contains(BuiltInRegistries.ITEM.getKey(assemble(arg0).getItem()).toString()));
    }

    @Override
    public PlacementInfo placementInfo() {
        return oldRecipe.placementInfo();
    }

    @Override
    public boolean showNotification() {
        return oldRecipe.showNotification();
    }

    @Override
    public CraftingBookCategory category() {
        return oldRecipe.category();
    }

    @Override
    public RecipeSerializer<? extends CraftingRecipe> getSerializer() {
        return oldRecipe.getSerializer();
    }
    
    @Override 
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        return oldRecipe.getRemainingItems(input);
    }
}
