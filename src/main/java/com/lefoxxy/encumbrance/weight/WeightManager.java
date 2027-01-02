package com.lefoxxy.encumbrance.weight;

import com.lefoxxy.encumbrance.EncumbranceMod;
import com.lefoxxy.encumbrance.config.EncumbranceConfig;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public final class WeightManager {
    private static final double MIN_ITEM_WEIGHT = 0.0D;
    private static final double MAX_ITEM_WEIGHT = 3.0D;
    private static final WeightSnapshot EMPTY_CLIENT_SNAPSHOT = new WeightSnapshot(0.0D, 0.0D, 0.0D, 0.0D);
    private static final Map<UUID, CachedWeight> PLAYER_WEIGHT_CACHE = new HashMap<>();
    private static final Map<Item, Double> ITEM_WEIGHT_CACHE = new HashMap<>();
    private static WeightRules rules;

    private WeightManager() {
    }

    private static WeightSnapshot createSnapshot(Player player) {
        double currentWeight = calculateCarriedWeight(player);
        double maxWeightBeforePenalty = EncumbranceConfig.MAX_WEIGHT_BEFORE_PENALTY.get();
        double fullPenaltyWeight = fullPenaltyWeight(maxWeightBeforePenalty);
        double penaltyRatio = calculatePenaltyRatio(currentWeight, maxWeightBeforePenalty, fullPenaltyWeight);

        return new WeightSnapshot(currentWeight, maxWeightBeforePenalty, fullPenaltyWeight, penaltyRatio);
    }

    public static double calculateCarriedWeight(Player player) {
        double total = 0.0D;

        for (ItemStack stack : player.getInventory().items) {
            total += getStackWeight(stack);
        }

        for (ItemStack stack : player.getInventory().offhand) {
            total += getStackWeight(stack);
        }

        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.ARMOR) {
                total += getStackWeight(player.getItemBySlot(slot));
            }
        }

        return total;
    }

    public static double getStackWeight(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0.0D;
        }

        return getItemWeight(stack) * stack.getCount();
    }

    public static synchronized double getItemWeight(ItemStack stack) {
        Double cached = ITEM_WEIGHT_CACHE.get(stack.getItem());
        if (cached == null) {
            cached = findItemWeight(stack);
            ITEM_WEIGHT_CACHE.put(stack.getItem(), cached);
        }
        return cached;
    }

    private static double calculatePenaltyRatio(double currentWeight, double startWeight, double fullWeight) {
        if (currentWeight <= startWeight) {
            return 0.0D;
        }

        if (fullWeight <= startWeight) {
            return 1.0D;
        }

        return Math.min(1.0D, (currentWeight - startWeight) / (fullWeight - startWeight));
    }

    private static double fullPenaltyWeight(double startWeight) {
        double configured = EncumbranceConfig.FULL_PENALTY_WEIGHT.get();
        return configured > 0.0D ? Math.max(startWeight, configured) : startWeight * 2.0D;
    }

    private static double findItemWeight(ItemStack stack) {
        if (rules == null) {
            rules = readRules();
        }

        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (key == null) {
            return rules.defaultWeight();
        }

        Double own = rules.items().get(key);
        if (own != null) {
            return own;
        }

        for (Map.Entry<TagKey<Item>, Double> tag : rules.tags().entrySet()) {
            if (stack.is(tag.getKey())) {
                return tag.getValue();
            }
        }

        return rules.mods().getOrDefault(key.getNamespace(), rules.defaultWeight());
    }

    private static WeightRules readRules() {
        WeightRules read = new WeightRules(new HashMap<>(), new LinkedHashMap<>(), new HashMap<>(), EncumbranceConfig.DEFAULT_ITEM_WEIGHT.get());
        for (String entry : EncumbranceConfig.GROUP_WEIGHTS.get()) {
            parseWeightEntry(entry, read);
        }
        for (String entry : EncumbranceConfig.ITEM_WEIGHTS.get()) {
            parseWeightEntry(entry, read);
        }
        return read;
    }

    /** Forgets every weight read from the config. Call it when the config or the item tags change. */
    public static synchronized void clearWeights() {
        rules = null;
        ITEM_WEIGHT_CACHE.clear();
    }

    private static void parseWeightEntry(String entry, WeightRules target) {
        String[] parts = entry.split("=", 2);
        if (parts.length != 2) {
            EncumbranceMod.LOGGER.warn("Ignoring malformed Encumbrance weight entry '{}'. Expected format: namespace:item = weight", entry);
            return;
        }

        String rawId = parts[0].trim();
        String rawWeight = parts[1].trim();
        double weight;
        try {
            weight = clamp(Double.parseDouble(rawWeight), MIN_ITEM_WEIGHT, MAX_ITEM_WEIGHT);
        } catch (NumberFormatException exception) {
            EncumbranceMod.LOGGER.warn("Ignoring Encumbrance weight entry '{}' because '{}' is not a number.", entry, rawWeight);
            return;
        }

        if (rawId.startsWith("#")) {
            ResourceLocation tag = ResourceLocation.tryParse(rawId.substring(1));
            if (tag == null) {
                EncumbranceMod.LOGGER.warn("Ignoring Encumbrance weight entry with invalid tag '{}'.", rawId);
                return;
            }
            target.tags().putIfAbsent(TagKey.create(Registries.ITEM, tag), weight);
            return;
        }

        if (rawId.endsWith(":*")) {
            String mod = rawId.substring(0, rawId.length() - 2);
            if (!ModList.get().isLoaded(mod)) {
                EncumbranceMod.LOGGER.warn("Ignoring Encumbrance weight entry '{}' because that mod is not installed.", rawId);
                return;
            }
            target.mods().put(mod, weight);
            return;
        }

        ResourceLocation location = ResourceLocation.tryParse(rawId);
        if (location == null || !isKnownItemOrBlock(location)) {
            EncumbranceMod.LOGGER.warn("Ignoring Encumbrance weight entry with unknown registry ID '{}'.", rawId);
            return;
        }
        target.items().put(location, weight);
    }

    private static boolean isKnownItemOrBlock(ResourceLocation location) {
        return ForgeRegistries.ITEMS.containsKey(location) || ForgeRegistries.BLOCKS.containsKey(location);
    }

    private static double clamp(double value, double minimum, double maximum) {
        if (Double.isNaN(value)) {
            return EncumbranceConfig.DEFAULT_ITEM_WEIGHT.get();
        }

        if (value < minimum) {
            return minimum;
        }

        if (value > maximum) {
            return maximum;
        }

        return value;
    }

    public static boolean shouldAffect(Player player) {
        if (!EncumbranceConfig.ENABLE_SYSTEM.get()) {
            return false;
        }

        if (player.isCreative() && !EncumbranceConfig.AFFECT_CREATIVE.get()) {
            return false;
        }

        if (player.isSpectator() && !EncumbranceConfig.AFFECT_SPECTATOR.get()) {
            return false;
        }

        return true;
    }

    public static boolean shouldUpdate(Player player) {
        int interval = Math.max(1, EncumbranceConfig.UPDATE_INTERVAL_TICKS.get());
        return player.tickCount % interval == 0;
    }

    public static void clearCachedSnapshot(Player player) {
        PLAYER_WEIGHT_CACHE.remove(player.getUUID());
    }

    public static synchronized void clearAllCachedSnapshots() {
        PLAYER_WEIGHT_CACHE.clear();
    }

    public static synchronized WeightSnapshot getOrUpdateSnapshot(Player player) {
        if (player.level().isClientSide()) {
            return EMPTY_CLIENT_SNAPSHOT;
        }

        UUID playerId = player.getUUID();
        CachedWeight cached = PLAYER_WEIGHT_CACHE.get(playerId);
        if (cached != null && player.tickCount < cached.nextUpdateTick()) {
            return cached.snapshot();
        }

        WeightSnapshot snapshot = createSnapshot(player);
        int interval = Math.max(1, EncumbranceConfig.UPDATE_INTERVAL_TICKS.get());
        PLAYER_WEIGHT_CACHE.put(playerId, new CachedWeight(snapshot, player.tickCount + interval));
        return snapshot;
    }

    private record WeightRules(
            Map<ResourceLocation, Double> items,
            Map<TagKey<Item>, Double> tags,
            Map<String, Double> mods,
            double defaultWeight) {
    }

    private record CachedWeight(WeightSnapshot snapshot, int nextUpdateTick) {
    }
}
