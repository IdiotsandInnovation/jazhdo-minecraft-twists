package com.itsjaz;

import java.awt.Dimension;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.function.Supplier;

import com.google.common.collect.ImmutableSet;
import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseCoralWallFanBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

@EventBusSubscriber(modid = Main.MODID)
public class EventListener {
    private static final Random random = new Random();
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Main.MODID);
    private static final Supplier<AttachmentType<Boolean>> RANDOM_CHUNKS_DATA = ATTACHMENT_TYPES.register("random_chunks_data", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL.fieldOf("random_chunks_data")).copyOnDeath().build());
    public  static final Supplier<AttachmentType<List<String>>> PLAYER_USED_RECIPES = ATTACHMENT_TYPES.register(
        "player_used_recipes",
        () -> AttachmentType.builder(() -> (List<String>) new ArrayList<String>()).serialize(Codec.list(Codec.STRING).fieldOf("player_used_recipes")).sync(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list())).build()
    );
    private static final Supplier<AttachmentType<String>> LAST_KILLED_MOB = ATTACHMENT_TYPES.register(
        "last_killed_mob",
        () -> AttachmentType.builder(() -> "").serialize(Codec.STRING.fieldOf("last_killed_mob")).sync(ByteBufCodecs.STRING_UTF8).copyOnDeath().build()
    );
    private static final List<MorphAttribute> MORPH_ATTRIBUTES = List.of(
            morphAttribute(Attributes.MAX_HEALTH, "morph_max_health"),
            morphAttribute(Attributes.MOVEMENT_SPEED, "morph_movement_speed"),
            morphAttribute(Attributes.JUMP_STRENGTH, "morph_jump_strength"),
            morphAttribute(Attributes.STEP_HEIGHT, "morph_step_height"),
            morphAttribute(Attributes.SAFE_FALL_DISTANCE, "morph_safe_fall_distance"),
            morphAttribute(Attributes.WATER_MOVEMENT_EFFICIENCY, "morph_water_movement"),
            morphAttribute(Attributes.BURNING_TIME, "morph_burning_time"),
            morphAttribute(Attributes.ATTACK_DAMAGE, "morph_attack_damage"),
            morphAttribute(Attributes.ATTACK_KNOCKBACK, "morph_attack_knockback"),
            morphAttribute(Attributes.KNOCKBACK_RESISTANCE, "morph_knockback_resistance"));
    private static final Map<String, MorphProfile> MORPH_PROFILES = new HashMap<>();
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
    private static Map<Character, List<Block>> blocksWithChars = new HashMap();

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        Main.LOGGER.info("HELLO from server starting");
        MORPH_PROFILES.clear();

        if (!randomChunksBlocksGenerated) {
            randomChunksBlocksGenerated = true;

            // Get all blocks for randomization
            List<BlockState> allPossibleBlocks = BuiltInRegistries.BLOCK.stream().filter((Block block) -> {
                BlockState state = block.defaultBlockState();
                return !state.isAir()
                        && !state.hasProperty(BlockStateProperties.BED_PART)
                        && !state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                        && !(block instanceof BaseCoralWallFanBlock)
                        && !state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty()
                        && state.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP)
                        && state.getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) >= 0.0f
                        && !(block instanceof CarpetBlock)
                        && !(block instanceof FallingBlock)
                        && !(block instanceof PressurePlateBlock);
            }).filter(block -> !allPossibleBlockStatesBlacklist.contains(block)).map((block -> block.defaultBlockState())).toList();
            
            allPossibleBlockStates = ImmutableSet.copyOf(allPossibleBlocks);

            // Also generate blocks with chars
            for (int a = 0; a < 26; a++) {
                char b = (char) ('A' + a);
                blocksWithChars.put(b, BuiltInRegistries.BLOCK.stream().filter(block -> blockNameContainsStartingLetter(block.getName().getString(), b)).toList());
            }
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

            setChunk(chunk, getRandomBlock(), level);
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (Config.MORPH_INTO_KILLED.isFalse()
                || !(event.getEntity() instanceof Mob mob)
                || !(event.getSource().getEntity() instanceof ServerPlayer killer)) return;

        killer.setData(LAST_KILLED_MOB.get(), BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString());
    }

    private static void setChunk(ChunkPos chunk, BlockState block, ServerLevel level) {
        MutableBlockPos blockPos = new MutableBlockPos();

        int minX = chunk.getMinBlockX(), minY = level.getMinY(), minZ = chunk.getMinBlockZ(), maxX = chunk.getMaxBlockX(), maxY = level.getMaxY(), maxZ = chunk.getMaxBlockZ();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y < maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    blockPos.set(x, y, z);
                    BlockState state = level.getBlockState(blockPos);
                    if (state.isAir() || state.getDestroySpeed(level, blockPos) < 0 || !state.getFluidState().isEmpty()
                            || state.hasBlockEntity()
                            || !state.isFaceSturdy(level, blockPos, Direction.UP)) continue;
                    level.setBlock(blockPos, block, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    public static BlockState getRandomBlock() {
        return (BlockState) allPossibleBlockStates.toArray()[random.nextInt(allPossibleBlockStates.size())];
    }
    public static char getRandomLetter(boolean uppercase) {
        return (char) ((uppercase ? 'A' : 'a') + random.nextInt(26));
    }
    private static <T> T getRandom(List<T> list) {
        if (list.isEmpty()) throw new IllegalArgumentException("A list has to have more than one element to be able to have a random value selected from it.");
        return list.get(random.nextInt(0, list.size()));
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            String killedMob = player.getData(LAST_KILLED_MOB.get());
            if (Config.MORPH_INTO_KILLED.isFalse() && !killedMob.isEmpty()) {
                player.setData(LAST_KILLED_MOB.get(), "");
                killedMob = "";
            }
            String morphId = !killedMob.isEmpty()
                    ? killedMob
                    : Config.CAN_MORPH.isTrue()
                            ? Identifier.withDefaultNamespace(Config.MORPH_MOB.get().name().toLowerCase(java.util.Locale.ROOT)).toString()
                            : "";
            double fallbackScale = Config.PLAYER_SIZE_ENABLED.isTrue() ? Config.PLAYER_SIZE.get() : 1.0;
            applyMorphProperties(player, morphId, fallbackScale);

            if (Config.CANT_TOUCH_COLOR.isTrue()) {
                String forbidden = Config.FORBIDDEN_COLOR.get().name().toLowerCase();
                BlockState standingOn = player.level().getBlockState(player.blockPosition().below());
                BlockState inBlock = player.level().getBlockState(player.blockPosition());
                boolean forbiddenBlock = standingOn.getBlock().getName().getString().toLowerCase().contains(forbidden)
                        || inBlock.getBlock().getName().getString().toLowerCase().contains(forbidden)
                        || BuiltInRegistries.BLOCK.getKey(standingOn.getBlock()).getPath().contains(forbidden)
                        || BuiltInRegistries.BLOCK.getKey(inBlock.getBlock()).getPath().contains(forbidden);
                if (forbiddenBlock) {
                    player.hurtServer((ServerLevel) player.level(), player.damageSources().magic(), 1.0f);
                }
            }

            if (Config.CANT_CONTROL.isTrue()) {
                switch (Config.FORBIDDEN_CONTROL.get()) {
                    case JUMP -> {
                        if (player.getDeltaMovement().y > 0.0) player.setDeltaMovement(player.getDeltaMovement().x, 0.0, player.getDeltaMovement().z);
                    }
                    case SNEAK -> player.setShiftKeyDown(false);
                    case SPRINT -> player.setSprinting(false);
                    case SWIM -> player.setSwimming(false);
                    default -> {
                    }
                }
            }

            XYZLocation previousLocation = previousTickPlayerLocations.get(player.getName().getString());
            if (Config.BLOCK_TRAIL.isTrue() && previousLocation != null
                    && !BlockPos.containing(previousLocation.x(), previousLocation.y(), previousLocation.z()).equals(player.blockPosition())) {
                BlockState trailBlock = getRandomBlock();
                BlockPos trailPosition = player.blockPosition().below();
                BlockState floorBlock = player.level().getBlockState(trailPosition);
                if (trailBlock != null && player.onGround()
                        && floorBlock.isFaceSturdy(player.level(), trailPosition, Direction.UP)
                        && !floorBlock.hasBlockEntity()
                        && floorBlock.getDestroySpeed(player.level(), trailPosition) >= 0.0f) {
                    player.level().setBlock(trailPosition, trailBlock, Block.UPDATE_ALL);
                }
            }
            if (Config.FLOOR_IS_HELD_BLOCK.isTrue()) {
                DimensionSafeBlockPos floorPosition = new DimensionSafeBlockPos(player.level().dimension(), player.blockPosition());
                DimensionSafeBlockPos previousFloorPosition = lastFloorHeldPositions.put(player.getUUID(), floorPosition);
                ItemStack item = player.getMainHandItem();
                BlockPos blockBelow = player.blockPosition().below();
                BlockState floorBlock = player.level().getBlockState(blockBelow);
                if (!floorPosition.equals(previousFloorPosition)
                        && player.onGround()
                        && floorBlock.isFaceSturdy(player.level(), blockBelow, Direction.UP)
                        && !item.isEmpty()
                        && item.getItem() instanceof BlockItem blockItem) {
                    BlockState blockState = blockItem.getBlock().defaultBlockState();
                    if (allPossibleBlockStates.contains(blockState)) player.level().setBlock(blockBelow, blockState, Block.UPDATE_ALL);
                }
            } else {
                lastFloorHeldPositions.remove(player.getUUID());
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

    private static MorphAttribute morphAttribute(Holder<Attribute> attribute, String name) {
        return new MorphAttribute(attribute, Identifier.fromNamespaceAndPath(Main.MODID, name));
    }

    private static void applyMorphProperties(ServerPlayer player, String morphId, double fallbackScale) {
        MorphProfile profile = morphId.isEmpty()
                ? null
                : MORPH_PROFILES.computeIfAbsent(morphId, id -> createMorphProfile(player, id));

        for (MorphAttribute morphAttribute : MORPH_ATTRIBUTES) {
            AttributeInstance playerAttribute = player.getAttribute(morphAttribute.attribute());
            if (playerAttribute == null) continue;

            Double targetValue = profile == null ? null : profile.attributes().get(morphAttribute.attribute());
            if (targetValue == null) {
                playerAttribute.removeModifier(morphAttribute.modifierId());
                continue;
            }

            double modifierValue = targetValue - playerAttribute.getBaseValue();
            if (Math.abs(modifierValue) < 1.0e-6) {
                playerAttribute.removeModifier(morphAttribute.modifierId());
            } else {
                AttributeModifier existing = playerAttribute.getModifier(morphAttribute.modifierId());
                if (existing == null
                        || existing.operation() != AttributeModifier.Operation.ADD_VALUE
                        || Math.abs(existing.amount() - modifierValue) >= 1.0e-6) {
                    playerAttribute.addOrUpdateTransientModifier(new AttributeModifier(
                            morphAttribute.modifierId(), modifierValue, AttributeModifier.Operation.ADD_VALUE));
                }
            }
        }

        AttributeInstance scaleAttribute = player.getAttribute(Attributes.SCALE);
        if (scaleAttribute != null) {
            double targetScale = profile == null ? fallbackScale : profile.scale();
            if (Math.abs(scaleAttribute.getBaseValue() - targetScale) >= 1.0e-6) {
                scaleAttribute.setBaseValue(targetScale);
            }
        }

        if (profile != null) {
            if (profile.fireImmune()) {
                refreshMorphEffect(player, MobEffects.FIRE_RESISTANCE);
            }
            if (profile.canBreatheUnderwater()) {
                refreshMorphEffect(player, MobEffects.WATER_BREATHING);
            }
            player.setHealth(Math.min(player.getHealth(), player.getMaxHealth()));
        }
    }

    private static void refreshMorphEffect(ServerPlayer player, Holder<MobEffect> effect) {
        MobEffectInstance current = player.getEffect(effect);
        if (current == null || current.getDuration() <= 20) {
            player.addEffect(new MobEffectInstance(effect, 40, 0, true, false, false));
        }
    }

    private static MorphProfile createMorphProfile(ServerPlayer player, String morphId) {
        Identifier identifier = Identifier.tryParse(morphId);
        if (identifier == null) return null;

        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(identifier).orElse(null);
        if (type == null) return null;

        Entity entity = type.create(player.level(), EntitySpawnReason.LOAD);
        if (!(entity instanceof LivingEntity living)) return null;

        Map<Holder<Attribute>, Double> attributes = new HashMap<>();
        for (MorphAttribute morphAttribute : MORPH_ATTRIBUTES) {
            AttributeInstance instance = living.getAttribute(morphAttribute.attribute());
            if (instance != null) attributes.put(morphAttribute.attribute(), instance.getValue());
        }

        boolean canBreatheUnderwater = living instanceof Mob mob && mob.canBreatheUnderwater();
        return new MorphProfile(
                Map.copyOf(attributes),
                living.getBbHeight() / 1.8,
                living.fireImmune(),
                canBreatheUnderwater);
    }

    private static int serverTick = 0;
    private static boolean stepOnALetterTimer;
    private static char stepOnALetterLetter;
    private static int inventoryShuffleTick;
    private static int randomItemGiftTick;
    private record DimensionSafeChunkPos(ResourceKey<Level> dimension, ChunkPos chunkPos) {}
    private record DimensionSafeBlockPos(ResourceKey<Level> dimension, BlockPos blockPos) {}
    private record MorphAttribute(Holder<Attribute> attribute, Identifier modifierId) {}
    private record MorphProfile(
            Map<Holder<Attribute>, Double> attributes,
            double scale,
            boolean fireImmune,
            boolean canBreatheUnderwater) {}
    private static final Map<UUID, DimensionSafeBlockPos> lastFloorHeldPositions = new HashMap<>();
    private record SavedChunk(List<PalettedContainer<BlockState>> chunks, List<CompoundTag> blockEntities) {}
    private static Map<DimensionSafeChunkPos, SavedChunk> stepOnALetterChunks = new HashMap<>();
    @SubscribeEvent 
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        previousTickPlayerLocations = new HashMap<String, XYZLocation>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) previousTickPlayerLocations.put(p.getName().getString(), new XYZLocation(p));

        if (Config.INVENTORY_SHUFFLE.isTrue()) {
            inventoryShuffleTick++;
            if (inventoryShuffleTick >= 1800) {
                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                    Inventory inventory = player.getInventory();
                    List<Integer> occupiedSlots = new ArrayList<>();
                    for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                        if (!inventory.getItem(slot).isEmpty()) occupiedSlots.add(slot);
                    }
                    if (occupiedSlots.size() > 1) {
                        for (int slot = occupiedSlots.size() - 1; slot > 0; slot--) {
                            int swapIndex = random.nextInt(slot + 1);
                            int first = occupiedSlots.get(slot);
                            int second = occupiedSlots.get(swapIndex);
                            ItemStack firstItem = inventory.getItem(first).copy();
                            ItemStack secondItem = inventory.getItem(second).copy();
                            inventory.setItem(first, secondItem);
                            inventory.setItem(second, firstItem);
                        }
                    }
                }
                inventoryShuffleTick = 0;
            }
        } else {
            inventoryShuffleTick = 0;
        }

        if (Config.RANDOM_ITEM_GIFT.isTrue()) {
            randomItemGiftTick++;
            if (randomItemGiftTick >= 1200) {
                List<net.minecraft.world.item.Item> availableItems = BuiltInRegistries.ITEM.stream()
                        .filter(item -> item != Items.AIR)
                        .toList();
                if (!availableItems.isEmpty()) {
                    for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                        net.minecraft.world.item.Item item = getRandom(availableItems);
                        player.addItem(new ItemStack(item));
                    }
                }
                randomItemGiftTick = 0;
            }
        } else {
            randomItemGiftTick = 0;
        }

        // Check tick for whether or not its been 2 minutes
        if (Config.STEP_ON_A_LETTER.isTrue()) {
            serverTick++;
            if (serverTick == 2400) stepOnALetterTimer = true;
        }
        if (stepOnALetterTimer) {
            int current = 15 - ((serverTick - 2400) / 20);
            if (current > 10) {
                if ((serverTick - 2400) % 5 == 0) {
                    stepOnALetterLetter = getRandomLetter(true);
                    sendServerWideTitle(server, 1, 3, 1, Component.literal(String.valueOf(stepOnALetterLetter)), Component.literal("Spinning...").withColor(TextColor.GRAY));
                }
            } else if (current > 0) {
                sendServerWideTitle(server, 0, 15, 5, Component.literal(String.valueOf(stepOnALetterLetter)), Component.literal("Gone in " + Integer.toString(current) + "s").withColor(TextColor.GOLD));
            } else if (serverTick == 2700) {
                stepOnALetterChunks.clear();
                Set<DimensionSafeChunkPos> chunks2Delete = new HashSet<>();
                for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                    ChunkPos playerChunk = ChunkPos.containing(p.getOnPos());
                    for (int z = playerChunk.z() - 2; z <= playerChunk.z() + 2; z++) for (int x = playerChunk.x() - 2; x <= playerChunk.x() + 2; x++) chunks2Delete.add(new DimensionSafeChunkPos(p.level().dimension(), new ChunkPos(x, z)));
                    sendTitle(p, 5, 10, 30, Component.literal("Gone!"), Component.empty());
                }
                for (DimensionSafeChunkPos chunk : chunks2Delete) {
                    ServerLevel level = server.getLevel(chunk.dimension());
                    ChunkAccess chunkAccess = level.getChunk(chunk.chunkPos().x(), chunk.chunkPos().z());
                    List<PalettedContainer<BlockState>> toStore = new ArrayList<>();
                    for (LevelChunkSection section : chunkAccess.getSections()) toStore.add(section.getStates().copy());
                    List<CompoundTag> entities = new ArrayList<>();
                    LevelChunk levelChunk = level.getChunkSource().getChunk(chunk.chunkPos().x(), chunk.chunkPos().z(), false);
                    for (BlockEntity blockEntity : levelChunk.getBlockEntities().values()) entities.add(blockEntity.saveWithFullMetadata(level.registryAccess()));
                    stepOnALetterChunks.put(chunk, new SavedChunk(toStore, entities));

                    BlockState airState = Blocks.AIR.defaultBlockState();
                    MutableBlockPos blockPos = new MutableBlockPos();
                    for (int i = 0; i < chunkAccess.getSectionsCount(); i++) {
                        LevelChunkSection section = chunkAccess.getSection(i);
                        for (int x = 0; x < 16; x++) {
                            for (int y = 0; y < 16; y++) {
                                for (int z = 0; z < 16; z++) {
                                    BlockState currentBlockState = section.getBlockState(x, y, z);
                                    if (blocksWithChars.get(stepOnALetterLetter).contains(currentBlockState.getBlock())) {
                                        if (currentBlockState.hasBlockEntity()) {
                                            blockPos.set(chunk.chunkPos().getBlockX(x), (chunkAccess.getSectionYFromSectionIndex(y) * 16) + y, chunk.chunkPos().getBlockZ(z));
                                            chunkAccess.removeBlockEntity(blockPos);
                                        }
                                        section.setBlockState(x, y, z, airState, false);
                                    }
                                }
                            }
                        }
                    }

                    levelChunk.markUnsaved();

                    for (ServerPlayer p : level.getChunkSource().chunkMap.getPlayers(chunk.chunkPos(), false)) p.connection.send(new ClientboundLevelChunkWithLightPacket(levelChunk, level.getLightEngine(), null, null));
                }
            } else if (current > -20) {

            } else {
                for (Entry<DimensionSafeChunkPos, SavedChunk> chunks : stepOnALetterChunks.entrySet()) {
                    DimensionSafeChunkPos dimensionSafeChunkPos = chunks.getKey();
                    ServerLevel level = server.getLevel(dimensionSafeChunkPos.dimension());
                    ChunkPos chunkPos = dimensionSafeChunkPos.chunkPos();
                    SavedChunk savedChunk = chunks.getValue();
                    List<PalettedContainer<BlockState>> palettedContainerChunks = savedChunk.chunks();
                    ChunkAccess chunkAccess = level.getChunk(chunkPos.x(), chunkPos.z());
                    LevelChunk levelChunk = level.getChunkSource().getChunk(chunkPos.x(), chunkPos.z(), false);

                    LevelChunkSection[] sections = chunkAccess.getSections();
                    for (int i = 0; i < sections.length; i++) {
                        LevelChunkSection section = sections[i];
                        PalettedContainer<BlockState> palettedContainer = palettedContainerChunks.get(i);
                        for (int x = 0; x < 16; x++) {
                            for (int y = 0; y < 16; y++) {
                                for (int z = 0; z < 16; z++) {
                                    section.setBlockState(x, y, z, palettedContainer.get(x, y, z));
                                }
                            }
                        }
                    }

                    for (CompoundTag tag : savedChunk.blockEntities()) {
                        BlockPos pos = BlockEntity.getPosFromTag(chunkPos, tag);
                        levelChunk.addAndRegisterBlockEntity(BlockEntity.loadStatic(pos, chunkAccess.getBlockState(pos), tag, level.registryAccess()));
                    }

                    for (ServerPlayer p : level.getChunkSource().chunkMap.getPlayers(chunkPos, false)) p.connection.send(new ClientboundLevelChunkWithLightPacket(levelChunk, level.getLightEngine(), null, null));
                }

                stepOnALetterTimer = false;
                serverTick = 0;
            }
        }
    }
    private static boolean blockNameContainsStartingLetter(String block, char letter) {
        String[] parts = block.split(" ");
        for (String part : parts) if (part.charAt(0) == letter) return true;
        return false;
    }

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        if (Config.CANT_CONTROL.isTrue() && Config.FORBIDDEN_CONTROL.get() == Config.ForbiddenControl.ATTACK) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPlayerInteract(PlayerInteractEvent.RightClickBlock event) {
        if (Config.CANT_CONTROL.isTrue() && Config.FORBIDDEN_CONTROL.get() == Config.ForbiddenControl.USE) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPlayerInteractItem(PlayerInteractEvent.RightClickItem event) {
        if (Config.CANT_CONTROL.isTrue() && Config.FORBIDDEN_CONTROL.get() == Config.ForbiddenControl.USE) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onItemToss(ItemTossEvent event) {
        if (Config.CANT_CONTROL.isTrue() && Config.FORBIDDEN_CONTROL.get() == Config.ForbiddenControl.DROP) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onBlockBreak(BreakBlockEvent event) {
        if (!Config.RANDOM_DROPS.isTrue() || !(event.getPlayer() instanceof ServerPlayer) || !(event.getLevel() instanceof ServerLevel level)) return;

        List<net.minecraft.world.item.Item> availableItems = BuiltInRegistries.ITEM.stream()
                .filter(item -> item != Items.AIR)
                .toList();
        if (availableItems.isEmpty()) return;

        BlockPos pos = event.getPos();
        ItemStack stack = new ItemStack(getRandom(availableItems), 1);
        level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack));
    }

    @SubscribeEvent 
    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (Config.PLACED_BLOCK_REPLACES_CHUNK.isTrue() && event.getEntity() instanceof ServerPlayer player) {
            BlockState block = event.getPlacedBlock();
            if (allPossibleBlockStates.contains(block)) {
                BlockPos blockPos = event.getBlockSnapshot().getPos();
                setChunk(ChunkPos.containing(blockPos), block, player.level());
            }
        }
    }

    @SubscribeEvent 
    public static void onAdvancementEarn(AdvancementEvent.AdvancementEarnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Identifier id = event.getAdvancement().id();
            switch (Config.GOAL.get()) {
                case Config.Goal.GAME_END -> {
                    if (id.equals(Identifier.withDefaultNamespace("end/kill_dragon"))) reachedGoal(player);
                }
                case Config.Goal.DIAMONDS -> {
                    if (id.equals(Identifier.withDefaultNamespace("story/mine_diamond"))) reachedGoal(player);
                }
            }
        }
    }

    public static void reachedGoal(ServerPlayer player) {
        Main.LOGGER.info("Player {} has completed the challenge.", player.getName().getString());
        Config.WinText winText = Config.WIN_TEXT.get();
        sendTitle(player, 10, 70, 20, winText.getSecondary() == null ? Component.empty() : Component.literal(winText.getSecondary()).withColor(TextColor.DARK_GREEN), Component.literal(winText.getText()).withColor(TextColor.GREEN));
    }
    private static void sendServerWideTitle(MinecraftServer server, int fadeIn, int stay, int fadeOut, Component title, Component subtitle) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) sendTitle(p, fadeIn, stay, fadeOut, title, subtitle);
    }
    private static void sendTitle(ServerPlayer player, int fadeIn, int stay, int fadeOut, Component title, Component subtitle) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(fadeIn, stay, fadeOut));
        player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
        player.connection.send(new ClientboundSetTitleTextPacket(title));
    }
}
