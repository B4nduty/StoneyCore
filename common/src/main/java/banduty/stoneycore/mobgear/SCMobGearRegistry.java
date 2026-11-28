package banduty.stoneycore.mobgear;

import banduty.stoneycore.mobgear.data.MobGearEntry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class SCMobGearRegistry {
    /** An item that can be picked for a mob, with the weight it has for that mob and its current mount. */
    public record WeightedItem(Item item, int weight) {
    }

    private record GearInfo(Item item, MobGearEntry entry) {
    }

    /** {@code slot} is null for weapons, {@code vehicle} is null when the mob is not riding. */
    private record CacheKey(EquipmentSlot slot, EntityType<?> mob, EntityType<?> vehicle) {
    }

    private static volatile List<GearInfo> WEAPONS = List.of();
    private static volatile Map<EquipmentSlot, List<GearInfo>> ARMOR = Map.of();
    private static volatile Map<EquipmentSlot, List<GearInfo>> ATTACHMENTS = Map.of();

    private static final Map<CacheKey, List<WeightedItem>> WEAPON_CACHE = new ConcurrentHashMap<>();
    private static final Map<CacheKey, List<WeightedItem>> ARMOR_CACHE = new ConcurrentHashMap<>();
    private static final Map<CacheKey, List<WeightedItem>> ATTACHMENT_CACHE = new ConcurrentHashMap<>();

    private SCMobGearRegistry() {
    }

    public static void applyDatapackData(Map<ResourceLocation, MobGearEntry> weaponData,
                                         Map<ResourceLocation, MobGearEntry> armorData,
                                         Map<ResourceLocation, MobGearEntry> attachmentData) {
        WEAPONS = buildList(weaponData);
        ARMOR = buildSlotMap(armorData);
        ATTACHMENTS = buildSlotMap(attachmentData);

        WEAPON_CACHE.clear();
        ARMOR_CACHE.clear();
        ATTACHMENT_CACHE.clear();
    }

    public static boolean hasWeapons(Mob mob) {
        return !resolveWeapons(mob).isEmpty();
    }

    public static boolean hasArmor(EquipmentSlot slot, Mob mob) {
        return !resolveSlot(ARMOR, ARMOR_CACHE, slot, mob).isEmpty();
    }

    public static boolean hasAttachments(EquipmentSlot slot, Mob mob) {
        return !resolveSlot(ATTACHMENTS, ATTACHMENT_CACHE, slot, mob).isEmpty();
    }

    public static Item getRandomWeapon(Mob mob, RandomSource random) {
        return pickWeighted(resolveWeapons(mob), random);
    }

    public static Item getRandomArmor(EquipmentSlot slot, Mob mob, RandomSource random) {
        return pickWeighted(resolveSlot(ARMOR, ARMOR_CACHE, slot, mob), random);
    }

    public static Item getRandomAttachment(EquipmentSlot slot, Mob mob, RandomSource random) {
        return pickWeighted(resolveSlot(ATTACHMENTS, ATTACHMENT_CACHE, slot, mob), random);
    }

    /** Every attachment this mob can get for the slot, with weights that already account for its mount. */
    public static List<WeightedItem> getAttachments(EquipmentSlot slot, Mob mob) {
        return resolveSlot(ATTACHMENTS, ATTACHMENT_CACHE, slot, mob);
    }

    /** Weighted random pick. Returns null when there is nothing to pick. */
    public static Item pickWeighted(List<WeightedItem> candidates, RandomSource random) {
        int total = 0;
        for (WeightedItem candidate : candidates) total += candidate.weight();
        if (total <= 0) return null;

        int roll = random.nextInt(total);
        for (WeightedItem candidate : candidates) {
            roll -= candidate.weight();
            if (roll < 0) return candidate.item();
        }
        return null;
    }

    private static List<GearInfo> buildList(Map<ResourceLocation, MobGearEntry> data) {
        List<GearInfo> list = new ArrayList<>();
        data.forEach((itemId, entry) -> resolveItem(itemId)
                .ifPresent(item -> list.add(new GearInfo(item, entry))));
        return List.copyOf(list);
    }

    private static Map<EquipmentSlot, List<GearInfo>> buildSlotMap(Map<ResourceLocation, MobGearEntry> data) {
        Map<EquipmentSlot, List<GearInfo>> grouped = new EnumMap<>(EquipmentSlot.class);

        data.forEach((itemId, entry) -> resolveItem(itemId).ifPresent(item ->
                grouped.computeIfAbsent(entry.slot(), s -> new ArrayList<>())
                        .add(new GearInfo(item, entry))));

        grouped.replaceAll((slot, list) -> List.copyOf(list));
        return Map.copyOf(grouped);
    }

    private static Optional<Item> resolveItem(ResourceLocation id) {
        return BuiltInRegistries.ITEM.getOptional(id);
    }

    private static List<WeightedItem> resolveWeapons(Mob mob) {
        CacheKey key = keyOf(null, mob);
        return WEAPON_CACHE.computeIfAbsent(key, k -> resolve(WEAPONS, k));
    }

    private static List<WeightedItem> resolveSlot(Map<EquipmentSlot, List<GearInfo>> registry,
                                                  Map<CacheKey, List<WeightedItem>> cache,
                                                  EquipmentSlot slot, Mob mob) {
        List<GearInfo> entries = registry.get(slot);
        if (entries == null || entries.isEmpty()) return List.of();

        return cache.computeIfAbsent(keyOf(slot, mob), k -> resolve(entries, k));
    }

    private static CacheKey keyOf(EquipmentSlot slot, Mob mob) {
        Entity vehicle = mob.getVehicle();
        return new CacheKey(slot, mob.getType(), vehicle == null ? null : vehicle.getType());
    }

    private static List<WeightedItem> resolve(List<GearInfo> entries, CacheKey key) {
        ResourceLocation mobId = BuiltInRegistries.ENTITY_TYPE.getKey(key.mob());
        ResourceLocation vehicleId = key.vehicle() == null ? null : BuiltInRegistries.ENTITY_TYPE.getKey(key.vehicle());

        List<WeightedItem> resolved = new ArrayList<>();
        for (GearInfo info : entries) {
            if (!info.entry().appliesTo(mobId)) continue;

            int weight = info.entry().weightFor(mobId, vehicleId);
            if (weight > 0) resolved.add(new WeightedItem(info.item(), weight));
        }
        return resolved.isEmpty() ? List.of() : List.copyOf(resolved);
    }
}