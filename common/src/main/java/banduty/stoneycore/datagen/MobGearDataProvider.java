package banduty.stoneycore.datagen;

import banduty.stoneycore.mobgear.data.*;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Registering the same item more than once adds to the earlier registration instead of replacing it:
 * the mob lists are combined and the weight rules are added together. When two registrations define a
 * rule for the same situation, the later call wins.
 */
public abstract class MobGearDataProvider implements DataProvider {
    private final PackOutput.PathProvider weaponPath;
    private final PackOutput.PathProvider armorPath;
    private final PackOutput.PathProvider attachmentPath;

    private final Map<ResourceLocation, MobGearWeaponData> weapons = new LinkedHashMap<>();
    private final Map<ResourceLocation, MobGearArmorData> armor = new LinkedHashMap<>();
    private final Map<ResourceLocation, MobGearAttachmentData> attachments = new LinkedHashMap<>();

    protected MobGearDataProvider(PackOutput packOutput) {
        this.weaponPath = packOutput.createPathProvider(PackOutput.Target.DATA_PACK, "mob_gear/weapon");
        this.armorPath = packOutput.createPathProvider(PackOutput.Target.DATA_PACK, "mob_gear/armor");
        this.attachmentPath = packOutput.createPathProvider(PackOutput.Target.DATA_PACK, "mob_gear/attachment");
    }

    protected abstract void addEntries();

    // ---- weapons ----

    protected final void weapon(Supplier<? extends Item> item, List<ResourceLocation> mobs) {
        weapon(item, MobGearSpec.of(mobs));
    }

    protected final void weapon(Supplier<? extends Item> item, List<ResourceLocation> mobs, boolean replace) {
        weapon(item, MobGearSpec.of(mobs).replace(replace));
    }

    protected final void weapon(Supplier<? extends Item> item, MobGearSpec spec) {
        weapons.merge(idOf(item),
                new MobGearWeaponData(spec.mobs(), Optional.empty(), spec.rules(), spec.replacing()),
                MobGearDataProvider::mergeWeapon);
    }

    @SafeVarargs
    protected final void weapons(List<ResourceLocation> mobs, Supplier<? extends Item>... items) {
        for (Supplier<? extends Item> item : items) weapon(item, mobs);
    }

    @SafeVarargs
    protected final void weapons(MobGearSpec spec, Supplier<? extends Item>... items) {
        for (Supplier<? extends Item> item : items) weapon(item, spec);
    }

    // ---- armor ----

    protected final void armor(EquipmentSlot slot, Supplier<? extends Item> item, List<ResourceLocation> mobs) {
        armor(slot, item, MobGearSpec.of(mobs));
    }

    protected final void armor(EquipmentSlot slot, Supplier<? extends Item> item,
                               List<ResourceLocation> mobs, boolean replace) {
        armor(slot, item, MobGearSpec.of(mobs).replace(replace));
    }

    protected final void armor(EquipmentSlot slot, Supplier<? extends Item> item, MobGearSpec spec) {
        ResourceLocation id = idOf(item);
        MobGearArmorData existing = armor.get(id);
        if (existing != null && existing.slot() != slot) {
            throw new IllegalStateException("Armor " + id + " is registered for both " + existing.slot() + " and " + slot);
        }
        armor.merge(id,
                new MobGearArmorData(slot, spec.mobs(), Optional.empty(), spec.rules(), spec.replacing()),
                MobGearDataProvider::mergeArmor);
    }

    protected final void armorSet(Supplier<? extends Item> helmet, Supplier<? extends Item> chestplate,
                                  Supplier<? extends Item> leggings, Supplier<? extends Item> boots,
                                  List<ResourceLocation> mobs) {
        if (helmet != null) armor(EquipmentSlot.HEAD, helmet, mobs);
        if (chestplate != null) armor(EquipmentSlot.CHEST, chestplate, mobs);
        if (leggings != null) armor(EquipmentSlot.LEGS, leggings, mobs);
        if (boots != null) armor(EquipmentSlot.FEET, boots, mobs);
    }

    // ---- attachments ----

    protected final void attachment(EquipmentSlot slot, Supplier<? extends Item> item, List<ResourceLocation> mobs) {
        attachment(slot, item, MobGearSpec.of(mobs));
    }

    protected final void attachment(EquipmentSlot slot, Supplier<? extends Item> item,
                                    List<ResourceLocation> mobs, boolean replace) {
        attachment(slot, item, MobGearSpec.of(mobs).replace(replace));
    }

    protected final void attachment(EquipmentSlot slot, Supplier<? extends Item> item, MobGearSpec spec) {
        ResourceLocation id = idOf(item);
        MobGearAttachmentData existing = attachments.get(id);
        if (existing != null && existing.slot() != slot) {
            throw new IllegalStateException("Attachment " + id + " is registered for both " + existing.slot() + " and " + slot);
        }
        attachments.merge(id,
                new MobGearAttachmentData(slot, spec.mobs(), Optional.empty(), spec.rules(), spec.replacing()),
                MobGearDataProvider::mergeAttachment);
    }

    @SafeVarargs
    protected final void attachments(EquipmentSlot slot, List<ResourceLocation> mobs,
                                     Supplier<? extends Item>... items) {
        for (Supplier<? extends Item> item : items) attachment(slot, item, mobs);
    }

    @SafeVarargs
    protected final void attachments(EquipmentSlot slot, MobGearSpec spec,
                                     Supplier<? extends Item>... items) {
        for (Supplier<? extends Item> item : items) attachment(slot, item, spec);
    }

    // ---- helpers ----

    protected static ResourceLocation idOf(Supplier<? extends Item> item) {
        return BuiltInRegistries.ITEM.getKey(item.get());
    }

    protected static List<ResourceLocation> mobs(EntityType<?>... types) {
        List<ResourceLocation> ids = new ArrayList<>();
        for (EntityType<?> type : types) {
            ids.add(BuiltInRegistries.ENTITY_TYPE.getKey(type));
        }
        return List.copyOf(ids);
    }

    private static MobGearWeaponData mergeWeapon(MobGearWeaponData a, MobGearWeaponData b) {
        return new MobGearWeaponData(unionMobs(a.mobs(), b.mobs()), b.weight().or(a::weight),
                mergeRules(a.weightRules(), b.weightRules()), a.replace() || b.replace());
    }

    private static MobGearArmorData mergeArmor(MobGearArmorData a, MobGearArmorData b) {
        return new MobGearArmorData(a.slot(), unionMobs(a.mobs(), b.mobs()), b.weight().or(a::weight),
                mergeRules(a.weightRules(), b.weightRules()), a.replace() || b.replace());
    }

    private static MobGearAttachmentData mergeAttachment(MobGearAttachmentData a, MobGearAttachmentData b) {
        return new MobGearAttachmentData(a.slot(), unionMobs(a.mobs(), b.mobs()), b.weight().or(a::weight),
                mergeRules(a.weightRules(), b.weightRules()), a.replace() || b.replace());
    }

    /** An empty list means "every mob", so combining it with anything stays "every mob". */
    private static List<ResourceLocation> unionMobs(List<ResourceLocation> a, List<ResourceLocation> b) {
        if (a.isEmpty() || b.isEmpty()) return List.of();
        Set<ResourceLocation> merged = new LinkedHashSet<>(a);
        merged.addAll(b);
        return List.copyOf(merged);
    }

    /** The later registration goes first, because the first matching rule wins. */
    private static List<MobGearWeightRule> mergeRules(List<MobGearWeightRule> earlier, List<MobGearWeightRule> later) {
        List<MobGearWeightRule> merged = new ArrayList<>(later);
        merged.addAll(earlier);
        return List.copyOf(merged);
    }

    @Override
    public final CompletableFuture<?> run(CachedOutput cache) {
        weapons.clear();
        armor.clear();
        attachments.clear();
        addEntries();

        List<CompletableFuture<?>> futures = new ArrayList<>();
        weapons.forEach((id, data) -> futures.add(save(cache, weaponPath, id, MobGearWeaponData.CODEC, data)));
        armor.forEach((id, data) -> futures.add(save(cache, armorPath, id, MobGearArmorData.CODEC, data)));
        attachments.forEach((id, data) -> futures.add(save(cache, attachmentPath, id, MobGearAttachmentData.CODEC, data)));

        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    private static <T> CompletableFuture<?> save(CachedOutput cache, PackOutput.PathProvider pathProvider,
                                                 ResourceLocation id, Codec<T> codec, T data) {
        JsonElement json = codec.encodeStart(JsonOps.INSTANCE, data).getOrThrow();
        return DataProvider.saveStable(cache, json, pathProvider.json(id));
    }

    @Override
    public String getName() {
        return "Mob Gear";
    }
}