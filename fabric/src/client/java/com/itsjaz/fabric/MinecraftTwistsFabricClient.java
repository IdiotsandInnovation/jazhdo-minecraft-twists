package com.itsjaz.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;

public final class MinecraftTwistsFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPreAttackCallback.EVENT.register((minecraft, player, clickCount) ->
                "ATTACK".equals(MinecraftTwistsConfig.getString("forbidden_control", "OFF")));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;
            switch (MinecraftTwistsConfig.getString("forbidden_control", "OFF")) {
                case "JUMP" -> client.options.keyJump.setDown(false);
                case "SNEAK" -> client.options.keyShift.setDown(false);
                case "SPRINT" -> client.options.keySprint.setDown(false);
                case "ATTACK" -> client.options.keyAttack.setDown(false);
                case "USE" -> client.options.keyUse.setDown(false);
                case "DROP" -> client.options.keyDrop.setDown(false);
                default -> { }
            }
        });
    }
}
