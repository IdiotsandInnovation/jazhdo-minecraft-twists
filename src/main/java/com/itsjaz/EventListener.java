package com.itsjaz;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;

import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.BaseCoralWallFanBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

@EventBusSubscriber(modid = Main.MODID)
public class EventListener {
    private static final List<BlockState> allPossibleBlocks = new ArrayList<>();
    private static final Random random = new Random();
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Main.MODID);
    private static final Supplier<AttachmentType<Boolean>> RANDOM_CHUNKS_DATA = ATTACHMENT_TYPES.register("random_chunks_data", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL.fieldOf("random_chunks_data")).build());

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        Main.LOGGER.info("HELLO from server starting");

        // Get all blocks for randomization
        allPossibleBlocks.clear();
        for (Block block : BuiltInRegistries.BLOCK) {
            BlockState state = block.defaultBlockState();
            //  && state.getFluidState().isEmpty() && !state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty()
            if (state.isAir() || state.hasProperty(BlockStateProperties.BED_PART) || state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) || block instanceof BaseCoralWallFanBlock || state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty() ||
            state.getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) <= 0.0f || block instanceof CarpetBlock) continue;
            allPossibleBlocks.add(state);
        }

        // Remove ones to not use
        for (Block block : List.of(Blocks.STRUCTURE_VOID, Blocks.COMMAND_BLOCK, Blocks.CHAIN_COMMAND_BLOCK, Blocks.REPEATING_COMMAND_BLOCK, Blocks.TRIAL_SPAWNER, Blocks.SPAWNER, Blocks.LADDER, Blocks.SMALL_AMETHYST_BUD,
            Blocks.MEDIUM_AMETHYST_BUD, Blocks.LARGE_AMETHYST_BUD, Blocks.AMETHYST_CLUSTER, Blocks.CHORUS_FLOWER, Blocks.CHORUS_PLANT, Blocks.CACTUS, Blocks.PISTON_HEAD)) allPossibleBlocks.remove(block.defaultBlockState());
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
            ServerLevel level = player.level();
            ChunkAccess chunkAccess = level.getChunk(chunk.x(), chunk.z());
            Boolean data = chunkAccess.getExistingDataOrNull(RANDOM_CHUNKS_DATA);
            if (Boolean.TRUE.equals(data)) return;
            chunkAccess.setData(RANDOM_CHUNKS_DATA, true);

            BlockState randomBlock = getRandomBlock();
            MutableBlockPos blockPos = new MutableBlockPos();

            int minX = chunk.getMinBlockX(), minY = level.getMinY(), minZ = chunk.getMinBlockZ();
            int maxX = chunk.getMaxBlockX(), maxY = level.getMaxY(), maxZ = chunk.getMaxBlockZ();
            for (int x = minX; x <= maxX; x++) {
                for (int y = minY; y < maxY; y++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        blockPos.set(x, y, z);
                        BlockState state = level.getBlockState(blockPos);
                        if (state.isAir() || state.is(Blocks.BEDROCK)) continue;
                        level.setBlock(blockPos, randomBlock, Block.UPDATE_CLIENTS);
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
                    // main.setupPlayerForConfig(player);
                }
            });
        }
    }
}
