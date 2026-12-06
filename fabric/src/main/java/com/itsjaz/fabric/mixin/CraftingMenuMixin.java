package com.itsjaz.fabric.mixin;

import com.itsjaz.fabric.MinecraftTwistsWorld;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.world.inventory.CraftingMenu")
public abstract class CraftingMenuMixin {
    @Inject(method = "slotChangedCraftingGrid", at = @At("TAIL"))
    private static void minecraftTwists$hideUsedRecipe(
            AbstractContainerMenu menu,
            ServerLevel level,
            Player player,
            CraftingContainer craftingGrid,
            ResultContainer result,
            RecipeHolder<CraftingRecipe> recipe,
            CallbackInfo callback) {
        if (!MinecraftTwistsWorld.singleUseCraftingEnabled()
                || !(player instanceof ServerPlayer serverPlayer)
                || recipe == null
                || !MinecraftTwistsWorld.hasUsedRecipe(serverPlayer, recipe.id().identifier().toString())) {
            return;
        }

        result.setItem(0, ItemStack.EMPTY);
        menu.setRemoteSlot(0, ItemStack.EMPTY);
    }
}
