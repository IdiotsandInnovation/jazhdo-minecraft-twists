package com.itsjaz.fabric;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.mojang.blaze3d.vertex.PoseStack;

public final class MinecraftTwistsMorphRenderer {
    private static final Map<Integer, Entity> MORPH_ENTITIES = new HashMap<>();

    private MinecraftTwistsMorphRenderer() {
    }

    public static boolean renderMobInstead(
            EntityRenderDispatcher dispatcher,
            EntityRenderState renderState,
            CameraRenderState camera,
            double x,
            double y,
            double z,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CallbackInfo callback) {
        if (!(renderState instanceof AvatarRenderState avatarState)) return false;
        String mobName = MinecraftTwistsConfig.getString("morph_mob", "OFF").toLowerCase();
        if ("off".equals(mobName)) return false;

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gui.screen() != null) return false;
        ClientLevel level = minecraft.level;
        if (level == null) return false;

        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace(mobName));
        if (type == null) return false;

        Entity entity = MORPH_ENTITIES.get(avatarState.id);
        if (entity == null || entity.getType() != type || entity.level() != level) {
            entity = type.create(level, EntitySpawnReason.LOAD);
            if (entity == null) return false;
            MORPH_ENTITIES.put(avatarState.id, entity);
        }

        entity.setPos(avatarState.x, avatarState.y, avatarState.z);
        entity.setYRot(avatarState.yRot);
        entity.setXRot(avatarState.xRot);
        entity.setYBodyRot(avatarState.bodyRot);

        EntityRenderState mobState = dispatcher.extractEntity(entity, 1.0f);
        dispatcher.submit(mobState, camera, x, y, z, poseStack, collector);
        callback.cancel();
        return true;
    }
}
