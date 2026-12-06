package com.itsjaz.fabric;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

public final class MinecraftTwistsWorld {
    private static final Random RANDOM = new Random();
    private static final List<BlockState> RANDOM_BLOCKS = new ArrayList<>();
    private static final List<Item> RANDOM_ITEMS = new ArrayList<>();
    private static final Map<UUID, BlockPos> LAST_POSITIONS = new HashMap<>();
    private static final Set<String> RANDOMIZED_CHUNKS = new HashSet<>();
    private static final AttachmentType<List<String>> USED_CRAFTING_RECIPES = AttachmentRegistry
            .<List<String>>builder()
            .initializer(ArrayList::new)
            .persistent(Codec.list(Codec.STRING))
            .copyOnDeath()
            .buildAndRegister(Identifier.fromNamespaceAndPath("minecrafttwists", "used_crafting_recipes"));
    private static final AttachmentType<String> LAST_KILLED_MOB = AttachmentRegistry
            .<String>builder()
            .initializer(() -> "")
            .persistent(Codec.STRING)
            .syncWith(ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.all())
            .copyOnDeath()
            .buildAndRegister(Identifier.fromNamespaceAndPath("minecrafttwists", "last_killed_mob"));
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
    private static int inventoryShuffleTicks;
    private static int itemGiftTicks;
    private static int letterTicks;
    private static char currentLetter;

    private MinecraftTwistsWorld() {
    }

    static void register() {
        ServerLifecycleEvents.SERVER_STARTED.register(MinecraftTwistsWorld::loadRegistries);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            reset();
            MORPH_PROFILES.clear();
        });
        ServerTickEvents.END_SERVER_TICK.register(MinecraftTwistsWorld::tick);
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (MinecraftTwistsConfig.get("morph_into_killed")
                    && entity instanceof Mob
                    && source.getEntity() instanceof ServerPlayer killer) {
                killer.setAttached(LAST_KILLED_MOB, BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
            }
        });

        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (player instanceof ServerPlayer serverPlayer) {
                if (MinecraftTwistsConfig.get("random_drops")) {
                    serverPlayer.addItem(new ItemStack(randomItem()));
                }
            }
        });

        AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) ->
                "ATTACK".equals(MinecraftTwistsConfig.getString("forbidden_control", "OFF"))
                        ? InteractionResult.FAIL : InteractionResult.PASS);

        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            String control = MinecraftTwistsConfig.getString("forbidden_control", "OFF");
            if ("USE".equals(control)) return InteractionResult.FAIL;

            if (!world.isClientSide() && MinecraftTwistsConfig.get("placed_block_replaces_chunk")
                    && player instanceof ServerPlayer serverPlayer
                    && player.getItemInHand(hand).getItem() instanceof BlockItem blockItem) {
                BlockPos target = hit.getBlockPos().relative(hit.getDirection());
                replaceChunk((ServerLevel) serverPlayer.level(), target, blockItem.getBlock().defaultBlockState());
            }
            return InteractionResult.PASS;
        });

        UseItemCallback.EVENT.register((player, world, hand) ->
                "USE".equals(MinecraftTwistsConfig.getString("forbidden_control", "OFF"))
                        ? InteractionResult.FAIL : InteractionResult.PASS);

        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) ->
                "USE".equals(MinecraftTwistsConfig.getString("forbidden_control", "OFF"))
                        ? InteractionResult.FAIL : InteractionResult.PASS);
    }

    public static boolean singleUseCraftingEnabled() {
        return MinecraftTwistsConfig.get("single_crafting_recipes");
    }

    public static String getLastKilledMob(Entity entity) {
        return entity.getAttachedOrElse(LAST_KILLED_MOB, "");
    }

    public static boolean hasUsedRecipe(ServerPlayer player, String recipeId) {
        return player.getAttachedOrElse(USED_CRAFTING_RECIPES, List.of()).contains(recipeId);
    }

    public static void markRecipeUsed(ServerPlayer player, String recipeId) {
        List<String> used = new ArrayList<>(player.getAttachedOrElse(USED_CRAFTING_RECIPES, List.of()));
        if (!used.contains(recipeId)) {
            used.add(recipeId);
            player.setAttached(USED_CRAFTING_RECIPES, used);
        }
    }

    private static void loadRegistries(MinecraftServer server) {
        RANDOM_BLOCKS.clear();
        RANDOM_ITEMS.clear();
        BuiltInRegistries.BLOCK.stream().forEach(block -> {
            BlockState state = block.defaultBlockState();
            if (!state.isAir() && !state.hasBlockEntity()
                    && !state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty()
                    && state.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP)
                    && state.getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) >= 0.0f) {
                RANDOM_BLOCKS.add(state);
            }
        });
        BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR).forEach(RANDOM_ITEMS::add);
    }

    private static void reset() {
        LAST_POSITIONS.clear();
        RANDOMIZED_CHUNKS.clear();
        inventoryShuffleTicks = 0;
        itemGiftTicks = 0;
        letterTicks = 0;
        currentLetter = '\0';
    }

    private static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            tickPlayer(player);
        }

        if (MinecraftTwistsConfig.get("inventory_shuffle") && ++inventoryShuffleTicks >= 1800) {
            server.getPlayerList().getPlayers().forEach(MinecraftTwistsWorld::shuffleInventory);
            inventoryShuffleTicks = 0;
        } else if (!MinecraftTwistsConfig.get("inventory_shuffle")) {
            inventoryShuffleTicks = 0;
        }

        if (MinecraftTwistsConfig.get("random_item_gift") && ++itemGiftTicks >= 1200) {
            server.getPlayerList().getPlayers().forEach(player -> player.addItem(new ItemStack(randomItem())));
            itemGiftTicks = 0;
        } else if (!MinecraftTwistsConfig.get("random_item_gift")) {
            itemGiftTicks = 0;
        }

        if (MinecraftTwistsConfig.get("step_on_a_letter")) {
            if (++letterTicks >= 1800) {
                letterTicks = 0;
                currentLetter = (char) ('A' + RANDOM.nextInt(26));
                server.getPlayerList().getPlayers().forEach(player ->
                        player.sendSystemMessage(net.minecraft.network.chat.Component.literal("Find a block starting with " + currentLetter), true));
            }
        } else {
            letterTicks = 0;
            currentLetter = '\0';
        }
    }

    private static void tickPlayer(ServerPlayer player) {
        String morph = MinecraftTwistsConfig.getString("morph_mob", "OFF");
        boolean morphIntoKilled = MinecraftTwistsConfig.get("morph_into_killed");
        String killedMob = player.getAttachedOrElse(LAST_KILLED_MOB, "");
        if (!morphIntoKilled && !killedMob.isEmpty()) {
            player.setAttached(LAST_KILLED_MOB, "");
            killedMob = "";
        }
        String morphId = !killedMob.isEmpty()
                ? killedMob
                : "OFF".equalsIgnoreCase(morph)
                        ? ""
                        : Identifier.withDefaultNamespace(morph.toLowerCase(java.util.Locale.ROOT)).toString();
        applyMorphProperties(player, morphId, MinecraftTwistsConfig.getDouble("player_size", -1.0));

        String control = MinecraftTwistsConfig.getString("forbidden_control", "OFF");
        switch (control) {
            case "JUMP" -> {
                if (player.getDeltaMovement().y > 0) {
                    player.setDeltaMovement(player.getDeltaMovement().x, 0, player.getDeltaMovement().z);
                }
            }

            case "SNEAK" -> player.setShiftKeyDown(false);
            case "SPRINT" -> player.setSprinting(false);
            case "SWIM" -> player.setSwimming(false);
            default -> { }
        }

        BlockPos current = player.blockPosition();
        BlockPos previous = LAST_POSITIONS.put(player.getUUID(), current);
        boolean enteredDifferentBlock = previous == null || !previous.equals(current);
        boolean moved = previous != null && enteredDifferentBlock;
        if (moved) {
            if (MinecraftTwistsConfig.get("block_trail")) {
                placeTrailBlock(player, current.below());
            }
            if (MinecraftTwistsConfig.get("walking_enchants_items")) {
                enchantRandomItem(player);
            }
        }

        BlockPos floorPosition = current.below();
        BlockState floorState = player.level().getBlockState(floorPosition);
        if (enteredDifferentBlock && player.onGround()
                && MinecraftTwistsConfig.get("floor_is_held_block")
                && floorState.isFaceSturdy(player.level(), floorPosition, Direction.UP)
                && player.getMainHandItem().getItem() instanceof BlockItem blockItem) {
            ((ServerLevel) player.level()).setBlock(floorPosition, blockItem.getBlock().defaultBlockState(), Block.UPDATE_ALL);
        }

        String color = MinecraftTwistsConfig.getString("forbidden_color", "OFF").toLowerCase();
        if (!"off".equals(color) && player.tickCount % 20 == 0
                && (hasColor(player.level().getBlockState(current.below()), color)
                || hasColor(player.level().getBlockState(current), color))) {
            player.hurtServer((ServerLevel) player.level(), player.damageSources().magic(), 1.0f);
        }

        if (MinecraftTwistsConfig.get("random_chunks")) {
            String chunkKey = player.level().dimension().identifier() + ":" + player.chunkPosition().pack();
            if (RANDOMIZED_CHUNKS.add(chunkKey)) {
                replaceChunk((ServerLevel) player.level(), current, randomBlock());
            }
        }

        if (MinecraftTwistsConfig.get("step_on_a_letter") && currentLetter != '\0'
                && player.tickCount % 100 == 0) {
            String blockName = BuiltInRegistries.BLOCK.getKey(player.level().getBlockState(current.below()).getBlock()).getPath();
            if (!blockName.toUpperCase().contains(String.valueOf(currentLetter))) {
                player.hurtServer((ServerLevel) player.level(), player.damageSources().magic(), 1.0f);
            }
        }
    }

    private static MorphAttribute morphAttribute(Holder<Attribute> attribute, String name) {
        return new MorphAttribute(attribute, Identifier.fromNamespaceAndPath("minecrafttwists", name));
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
            double targetScale = profile == null
                    ? (fallbackScale > 0.0 ? fallbackScale : 1.0)
                    : profile.scale();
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

    private static void shuffleInventory(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        List<Integer> occupied = new ArrayList<>();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (!inventory.getItem(slot).isEmpty()) occupied.add(slot);
        }
        for (int i = occupied.size() - 1; i > 0; i--) {
            int j = RANDOM.nextInt(i + 1);
            int first = occupied.get(i);
            int second = occupied.get(j);
            ItemStack swap = inventory.getItem(first).copy();
            inventory.setItem(first, inventory.getItem(second).copy());
            inventory.setItem(second, swap);
        }
    }

    private static void enchantRandomItem(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        List<ItemStack> items = new ArrayList<>();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty()) items.add(stack);
        }
        List<Holder.Reference<Enchantment>> enchantments =
                player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements().toList();
        if (!items.isEmpty() && !enchantments.isEmpty()) {
            ItemStack item = items.get(RANDOM.nextInt(items.size()));
            Holder<Enchantment> enchantment = enchantments.get(RANDOM.nextInt(enchantments.size()));
            item.enchant(enchantment, EnchantmentHelper.getItemEnchantmentLevel(enchantment, item) + 1);
        }
    }

    private static void placeTrailBlock(ServerPlayer player, BlockPos pos) {
        ServerLevel level = (ServerLevel) player.level();
        BlockState state = level.getBlockState(pos);
        if (player.onGround()
                && state.isFaceSturdy(level, pos, Direction.UP)
                && !state.hasBlockEntity()
                && state.getDestroySpeed(level, pos) >= 0.0f) {
            level.setBlock(pos, randomBlock(), Block.UPDATE_ALL);
        }
    }

    private static void replaceChunk(ServerLevel level, BlockPos position, BlockState replacement) {
        ChunkAccess chunk = level.getChunk(position);
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = minX; x < minX + 16; x++) {
            for (int y = level.getMinY(); y < level.getMaxY(); y++) {
                for (int z = minZ; z < minZ + 16; z++) {
                    cursor.set(x, y, z);
                    BlockState state = level.getBlockState(cursor);
                    if (!state.isAir() && state.getFluidState().isEmpty() && !state.hasBlockEntity()
                            && state.isFaceSturdy(level, cursor, Direction.UP)
                            && state.getDestroySpeed(level, cursor) >= 0) {
                        level.setBlock(cursor, replacement, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    private static boolean hasColor(BlockState state, String color) {
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return path.contains(color) && (path.contains("wool") || path.contains("concrete")
                || path.contains("terracotta") || path.contains("glass") || path.contains("carpet")
                || path.contains("banner") || path.contains("bed") || path.contains("candle")
                || path.contains("shulker_box"));
    }

    private static BlockState randomBlock() {
        if (RANDOM_BLOCKS.isEmpty()) return Blocks.STONE.defaultBlockState();
        return RANDOM_BLOCKS.get(RANDOM.nextInt(RANDOM_BLOCKS.size()));
    }

    private static Item randomItem() {
        if (RANDOM_ITEMS.isEmpty()) return Items.DIRT;
        return RANDOM_ITEMS.get(RANDOM.nextInt(RANDOM_ITEMS.size()));
    }

    private record MorphAttribute(Holder<Attribute> attribute, Identifier modifierId) {}
    private record MorphProfile(
            Map<Holder<Attribute>, Double> attributes,
            double scale,
            boolean fireImmune,
            boolean canBreatheUnderwater) {}
}
