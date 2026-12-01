package com.itsjaz;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;

public class EventListener {
    private final Main main;
    private MinecraftServer server;

    public EventListener(Main main) {
        this.main = main;
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        Main.LOGGER.info("HELLO from server starting");
        this.server = event.getServer();
    }
    
    @SubscribeEvent 
    public void onConfigReloading(ModConfigEvent.Reloading event) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            main.setupPlayerForConfig(player);
        }
    }

    @SubscribeEvent 
    public void onPlayerJoin(PlayerEvent.PlayerLoggedInEvent event) { 
        if (event.getEntity() instanceof ServerPlayer player) {
            main.setupPlayerForConfig(player);
        }
    }
}
