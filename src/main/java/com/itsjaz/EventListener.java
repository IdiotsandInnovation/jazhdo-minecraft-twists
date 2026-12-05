package com.itsjaz;

import java.awt.Color;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import com.google.common.collect.ImmutableSet;
import com.itsjaz.Config.Goal;
import com.mojang.serialization.Codec;

import io.netty.buffer.ByteBufConvertible;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.BaseCoralWallFanBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

@EventBusSubscriber(modid = Main.MODID)
public class EventListener {
    private static final Random random = new Random();
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Main.MODID);
    private static final Supplier<AttachmentType<Boolean>> RANDOM_CHUNKS_DATA = ATTACHMENT_TYPES.register("random_chunks_data", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL.fieldOf("random_chunks_data")).copyOnDeath().build());
    public  static final Supplier<AttachmentType<List<String>>> PLAYER_USED_RECIPES = ATTACHMENT_TYPES.register(
        "player_used_recipes",
        () -> AttachmentType.builder(() -> (List<String>) new ArrayList<String>()).serialize(Codec.list(Codec.STRING).fieldOf("player_used_recipes")).sync(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list())).build()
    );
    private static boolean randomChunksBlocksGenerated = false;
    private static ImmutableSet<BlockState> allPossibleBlockStates;
    private static final ImmutableSet<Block> allPossibleBlockStatesBlacklist = ImmutableSet.of(Blocks.SPAWNER, Blocks.LADDER, Blocks.SMALL_AMETHYST_BUD, Blocks.SNOW, Blocks.LILY_PAD, Blocks.MEDIUM_AMETHYST_BUD, Blocks.LARGE_AMETHYST_BUD, Blocks.AMETHYST_CLUSTER, Blocks.CHORUS_FLOWER,
                Blocks.CHORUS_PLANT, Blocks.CACTUS, Blocks.PISTON_HEAD, Blocks.BAMBOO, Blocks.COMPARATOR, Blocks.REPEATER, Blocks.AZALEA, Blocks.SHELF_MUSHROOM, Blocks.FLOWERING_AZALEA, Blocks.SCAFFOLDING, Blocks.PALE_MOSS_CARPET, Blocks.COCOA, Blocks.BIG_DRIPLEAF, Blocks.BIG_DRIPLEAF_STEM,
                Blocks.SMALL_DRIPLEAF, Blocks.SEA_PICKLE);
    private record XYZLocation(double x, double y, double z) {
        XYZLocation(ServerPlayer player) {
            this(player.getX(), player.getY(), player.getZ());
        }
    }
    private static HashMap<String, XYZLocation> previousTickPlayerLocations = new HashMap<>();

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        Main.LOGGER.info("HELLO from server starting");

        if (!randomChunksBlocksGenerated) {
            randomChunksBlocksGenerated = true;

            // Get all blocks for randomization
            List<BlockState> allPossibleBlocks = BuiltInRegistries.BLOCK.stream().filter((Block block) -> {
                BlockState state = block.defaultBlockState();
                return !(state.isAir() || state.hasProperty(BlockStateProperties.BED_PART) || state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) || block instanceof BaseCoralWallFanBlock || state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty() ||
                state.getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) < 0.0f || block instanceof CarpetBlock || block instanceof FallingBlock || block instanceof PressurePlateBlock);
            }).filter(block -> !allPossibleBlockStatesBlacklist.contains(block)).map((block -> block.defaultBlockState())).toList();
            
            allPossibleBlockStates = ImmutableSet.copyOf(allPossibleBlocks);
        }

        RecipeManager recipeManager = event.getServer().getRecipeManager();
        List<RecipeHolder<?>> newRecipes = new ArrayList<>();
        for (RecipeHolder<CraftingRecipe> holder : recipeManager.recipeMap().byType(RecipeType.CRAFTING)) newRecipes.add(new RecipeHolder<CraftingRecipe>(holder.id(), new RecipeWrapper(holder.value())));
        RecipeMap newRecipeMap = RecipeMap.createClient(newRecipes);
        try {
            Field recipesField = RecipeManager.class.getDeclaredField("recipes");
            recipesField.setAccessible(true);
            recipesField.set(recipeManager, newRecipeMap);
            recipeManager.finalizeRecipeLoading(event.getServer().getWorldData().enabledFeatures());
        } catch (NoSuchFieldException | IllegalAccessException | IllegalArgumentException ex) {
            ex.printStackTrace();
            Main.LOGGER.error("Failed to replace recipes. Error: {}", ex.getMessage());
        }
    }

    @SubscribeEvent 
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {}

    @SubscribeEvent 
    public static void onPlayerCraft(PlayerEvent.ItemCraftedEvent event) {
        if (Config.SINGLE_CRAFTING_RECIPES.isTrue() && event.getEntity() instanceof ServerPlayer player) {
            List<String> usedRecipes = new ArrayList<>(player.getData(PLAYER_USED_RECIPES));
            usedRecipes.add(BuiltInRegistries.ITEM.getKey(event.getCrafting().getItem()).toString());
            player.setData(PLAYER_USED_RECIPES, usedRecipes);
        }
    }
    // private static <T> String list2String(List<T> i, Function<T, String> stringify) {
    //     String o = "";
    //     for (T a : i) o += stringify.apply(a) + ", ";
    //     return "{" + o.substring(0, o.length() - 2) + "}";
    // }

    @SubscribeEvent
    public static void onPlayerEnteringSection(PlayerEvent.EnteringSection event) {
        // If there is no chunk navigation
        if (Config.RANDOM_CHUNKS.isFalse() || !event.didChunkChange()) return;

        if (event.getEntity() instanceof ServerPlayer player) {
            ChunkPos chunk = event.getNewPos().chunk();
            ServerLevel level = player.level();
            ChunkAccess chunkAccess = level.getChunk(chunk.x(), chunk.z());
            if (Boolean.TRUE.equals(chunkAccess.getExistingDataOrNull(RANDOM_CHUNKS_DATA))) return;
            chunkAccess.setData(RANDOM_CHUNKS_DATA, true);

            BlockState randomBlock = getRandomBlock();
            MutableBlockPos blockPos = new MutableBlockPos();

            int minX = chunk.getMinBlockX(), minY = level.getMinY(), minZ = chunk.getMinBlockZ(), maxX = chunk.getMaxBlockX(), maxY = level.getMaxY(), maxZ = chunk.getMaxBlockZ();
            for (int x = minX; x <= maxX; x++) {
                for (int y = minY; y < maxY; y++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        blockPos.set(x, y, z);
                        BlockState state = level.getBlockState(blockPos);
                        if (state.isAir() || state.getDestroySpeed(level, blockPos) < 0 || !state.getFluidState().isEmpty() || state.hasBlockEntity()) continue;
                        level.setBlock(blockPos, randomBlock, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    public static BlockState getRandomBlock() {
        return (BlockState) allPossibleBlockStates.toArray()[random.nextInt(0, allPossibleBlockStates.size())];
    }
    private static <T> T getRandom(List<T> list) {
        if (list.isEmpty()) throw new IllegalArgumentException("A list has to have more than one element to be able to have a random value selected from it.");
        return list.get(random.nextInt(0, list.size()));
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        // Check thread
        if (event.getEntity() instanceof ServerPlayer player) {
            if (Config.FLOOR_IS_HELD_BLOCK.isTrue()) {
                ItemStack item = player.getMainHandItem();
                if (!item.isEmpty() && item.getItem() instanceof BlockItem blockItem) {
                    BlockState blockState = blockItem.getBlock().defaultBlockState();
                    if (allPossibleBlockStates.contains(blockState)) player.level().setBlock(player.blockPosition().below(), blockState, Block.UPDATE_ALL);
                }
            }
            if (Config.WALKING_ENCHANTS_ITEMS.isTrue() && previousTickPlayerLocations.containsKey(player.getName().getString()) && !previousTickPlayerLocations.get(player.getName().getString()).equals(new XYZLocation(player))) {
                Inventory inv = player.getInventory();
                List<Integer> slots = new ArrayList<>();
                for (int i = 0; i < inv.getContainerSize(); i++) if (!inv.getItem(i).isEmpty()) slots.add(i);
                if (!slots.isEmpty()) {
                    ItemStack item = inv.getItem(getRandom(slots));
                    List<Holder.Reference<Enchantment>> enchantments = player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements().toList();
                    if (!enchantments.isEmpty()) {
                        Holder<Enchantment> enchantment = getRandom(enchantments);
                        item.enchant(enchantment, item.getEnchantmentLevel(enchantment) + 1);
                    }
                }
            }
        }
    }

    @SubscribeEvent 
    public static void onServerTick(ServerTickEvent.Post event) {
        previousTickPlayerLocations = new HashMap<String, XYZLocation>();
        for (ServerPlayer p : event.getServer().getPlayerList().getPlayers()) previousTickPlayerLocations.put(p.getName().getString(), new XYZLocation(p));
    }

    @SubscribeEvent 
    public static void onAdvancementEarn(AdvancementEvent.AdvancementEarnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Identifier id = event.getAdvancement().id();
            switch (Config.GOAL.get()) {
                case Config.Goal.GAME_END -> {
                    if (id.equals(Identifier.withDefaultNamespace("end/kill_dragon")) || id.equals(Identifier.withDefaultNamespace("end/respawn_dragon"))) reachedGoal(player);
                }
                case Config.Goal.DIAMONDS -> {
                    if (id.equals(Identifier.withDefaultNamespace("story/mine_diamond"))) reachedGoal(player);
                }
            }
        }
    }

    public static void reachedGoal(ServerPlayer player) {
        Main.LOGGER.info("Player {} has completed the challenge.", player.getName().getString());
        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
        Config.WinText winText = Config.WIN_TEXT.get();
        player.connection.send(new ClientboundSetSubtitleTextPacket(winText.getSecondary() == null ? Component.empty() : Component.literal(winText.getSecondary()).withColor(TextColor.DARK_GREEN)));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.literal(winText.getText()).withColor(TextColor.GREEN)));
    }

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
