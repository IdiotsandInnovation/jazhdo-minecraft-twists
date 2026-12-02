package com.itsjaz;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

@EventBusSubscriber(modid = Main.MODID)
public class EventListener {
    // private final Main main;
    private final List<BlockState> allPossibleBlocks = new ArrayList<>();
    private final Random random = new Random();

    // public EventListener(Main main) {
    //     this.main = main;
    // }

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        Main.LOGGER.info("HELLO from server starting");

        // Get all blocks for randomization
        for (Block block : BuiltInRegistries.BLOCK) {
            allPossibleBlocks.addAll(block.getStateDefinition().getPossibleStates());
        }
    }

    @SubscribeEvent 
    public static void onPlayerJoin(PlayerEvent.PlayerLoggedInEvent event) { 
        if (event.getEntity() instanceof ServerPlayer player) {
            // main.setupPlayerForConfig(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerMove(PlayerEvent.EnteringSection event) {
        // If there is no chunk navigation
        if (!event.didChunkChange()) return;

        if (event.getEntity() instanceof ServerPlayer player && Config.RANDOM_CHUNKS.isTrue()) {
            ChunkPos chunk = event.getNewPos().chunk();
            ChunkAccess chunkAccess = player.level().getChunk(chunk.getWorldPosition());

            BlockState randomBlock = getRandomBlock();

            LevelChunkSection[] sections = chunkAccess.getSections();
            for (LevelChunkSection section : sections) {
                for (int x = 0; x < 16; x++) {
                    for (int y = 0; y < 16; y++) {
                        for (int z = 0; z < 16; z++) {
                            section.setBlockState(x, y, z, randomBlock);
                        }
                    }
                }
            }
        }
    }

    public static BlockState getRandomBlock() {
        return allPossibleBlocks.get(random.nextInt(0, allPossibleBlocks.size()));
    }

    // --- Mod bus listeners ---

    @SubscribeEvent
    public static void onConfigReloading(ModConfigEvent.Reloading event) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            server.execute(() -> {
                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                    main.setupPlayerForConfig(player);
                }
            });
        }
    }
}
