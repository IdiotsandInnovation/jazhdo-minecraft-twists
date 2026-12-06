package com.itsjaz.fabric.mixin;

import com.itsjaz.fabric.MinecraftTwistsWorld;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ResultSlot.class)
public abstract class ResultSlotMixin {
    @Shadow
    @Final
    private CraftingContainer craftSlots;

    @Inject(method = "onTake", at = @At("HEAD"))
    private void minecraftTwists$markRecipeUsed(Player player, ItemStack craftedStack, CallbackInfo callback) {
        if (!MinecraftTwistsWorld.singleUseCraftingEnabled()
                || !(player instanceof ServerPlayer serverPlayer)) {
            return;
        }

        serverPlayer.level().getServer().getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, this.craftSlots.asCraftInput(), serverPlayer.level())
                .map(RecipeHolder::id)
                .ifPresent(recipeId -> MinecraftTwistsWorld.markRecipeUsed(
                        serverPlayer, recipeId.identifier().toString()));
    }
}
