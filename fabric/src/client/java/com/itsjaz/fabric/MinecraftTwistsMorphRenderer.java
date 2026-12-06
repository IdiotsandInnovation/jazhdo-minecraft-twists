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
    private static boolean submittingMorph;
    private static int nextMorphEntityId = Integer.MAX_VALUE;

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
        if (submittingMorph || !(renderState instanceof AvatarRenderState avatarState)) return false;
        String mobName = MinecraftTwistsConfig.getString("morph_mob", "OFF").toLowerCase();

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gui.screen() != null) return false;
        ClientLevel level = minecraft.level;
        if (level == null) return false;

        Entity avatar = level.getEntity(avatarState.id);
        if (avatar != null) {
            String killedMob = MinecraftTwistsWorld.getLastKilledMob(avatar);
            if (!killedMob.isEmpty()) mobName = killedMob;
        }
        if ("off".equals(mobName)) return false;

        Identifier mobId = mobName.contains(":")
                ? Identifier.tryParse(mobName)
                : Identifier.withDefaultNamespace(mobName);
        if (mobId == null) return false;
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getValue(mobId);
        if (type == null) return false;

        Entity entity = MORPH_ENTITIES.get(avatarState.id);
        if (entity == null || entity.getType() != type || entity.level() != level) {
            entity = type.create(level, EntitySpawnReason.LOAD);
            if (entity == null) return false;
            entity.setId(nextMorphEntityId--);
            MORPH_ENTITIES.put(avatarState.id, entity);
        }

        entity.setPos(avatarState.x, avatarState.y, avatarState.z);
        entity.setYRot(avatarState.yRot);
        entity.setXRot(avatarState.xRot);
        entity.setYBodyRot(avatarState.bodyRot);

        submittingMorph = true;
        try {
            EntityRenderState mobState = dispatcher.extractEntity(entity, 1.0f);
            if (mobState instanceof AvatarRenderState) return false;
            dispatcher.submit(mobState, camera, x, y, z, poseStack, collector);
        } finally {
            submittingMorph = false;
        }
        callback.cancel();
        return true;
    }
}
