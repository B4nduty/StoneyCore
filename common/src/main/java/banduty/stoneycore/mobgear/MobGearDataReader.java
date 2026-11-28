package banduty.stoneycore.mobgear;

import banduty.stoneycore.StoneyCore;
import banduty.stoneycore.mobgear.data.MobGearArmorData;
import banduty.stoneycore.mobgear.data.MobGearAttachmentData;
import banduty.stoneycore.mobgear.data.MobGearEntry;
import banduty.stoneycore.mobgear.data.MobGearEntryData;
import banduty.stoneycore.mobgear.data.MobGearWeaponData;
import banduty.stoneycore.mobgear.data.MobGearWeightRule;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.EquipmentSlot;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

public final class MobGearDataReader {
    private static final String WEAPON_PATH = "mob_gear/weapon";
    private static final String ARMOR_PATH = "mob_gear/armor";
    private static final String ATTACHMENT_PATH = "mob_gear/attachment";

    /** Weapons are stored with {@link EquipmentSlot#MAINHAND}. */
    public record Result(Map<ResourceLocation, MobGearEntry> weapons,
                         Map<ResourceLocation, MobGearEntry> armor,
                         Map<ResourceLocation, MobGearEntry> attachments) {
    }

    private MobGearDataReader() {
    }

    public static Result readAll(ResourceManager resourceManager) {
        return new Result(
                read(resourceManager, WEAPON_PATH, MobGearWeaponData.CODEC, data -> EquipmentSlot.MAINHAND),
                read(resourceManager, ARMOR_PATH, MobGearArmorData.CODEC, MobGearArmorData::slot),
                read(resourceManager, ATTACHMENT_PATH, MobGearAttachmentData.CODEC, MobGearAttachmentData::slot)
        );
    }

    /**
     * Merges every datapack's file for an item. Resource stacks are processed from lower to higher priority:
     * <ul>
     *   <li>{@code mobs} are added together,</li>
     *   <li>{@code weight_rules} of a higher-priority pack are checked first,</li>
     *   <li>{@code slot} and {@code weight} use the highest-priority pack that specifies them,</li>
     *   <li>{@code replace: true} discards mobs, weight and rules from lower-priority packs.</li>
     * </ul>
     */
    private static <T extends MobGearEntryData> Map<ResourceLocation, MobGearEntry> read(
            ResourceManager manager, String path, Codec<T> codec, Function<T, EquipmentSlot> slotGetter) {

        Map<ResourceLocation, MobGearEntry> result = new HashMap<>();
        Map<ResourceLocation, List<Resource>> stacks =
                manager.listResourceStacks(path, id -> id.getPath().endsWith(".json"));

        stacks.forEach((fileId, resources) -> {
            ResourceLocation itemId = toItemId(fileId, path);
            if (itemId == null) return;

            List<ResourceLocation> mobs = new ArrayList<>();
            List<MobGearWeightRule> rules = new ArrayList<>();
            int weight = MobGearEntryData.DEFAULT_WEIGHT;
            EquipmentSlot slot = null;
            boolean hasValidData = false;

            for (Resource resource : resources) {
                Optional<T> parsed = parse(resource, codec, fileId);
                if (parsed.isEmpty()) continue;

                T data = parsed.get();
                EquipmentSlot nextSlot = slotGetter.apply(data);

                if (hasValidData && slot != null && nextSlot != null && !slot.equals(nextSlot)) {
                    StoneyCore.LOG.warn("Mob gear slot changed between datapacks for {}: {} -> {}",
                            fileId, slot, nextSlot);
                }

                if (data.replace()) {
                    mobs.clear();
                    rules.clear();
                    weight = MobGearEntryData.DEFAULT_WEIGHT;
                }

                mobs.addAll(data.mobs());
                // The first matching rule wins, so a higher-priority pack's rules go in front.
                rules.addAll(0, data.weightRules());

                if (data.weight().isPresent()) weight = data.weight().get();
                if (nextSlot != null) slot = nextSlot;

                hasValidData = true;
            }

            if (hasValidData && slot != null) {
                result.put(itemId, new MobGearEntry(slot, List.copyOf(mobs), weight, List.copyOf(rules)));
            }
        });

        return result;
    }

    private static ResourceLocation toItemId(ResourceLocation fileId, String basePath) {
        String path = fileId.getPath();
        int prefixLength = basePath.length() + 1;
        int suffixLength = ".json".length();
        if (path.length() <= prefixLength + suffixLength) return null;

        String itemPath = path.substring(prefixLength, path.length() - suffixLength);
        return ResourceLocation.tryBuild(fileId.getNamespace(), itemPath);
    }

    private static <T> Optional<T> parse(Resource resource, Codec<T> codec, ResourceLocation fileId) {
        try (InputStream stream = resource.open()) {
            JsonElement element = JsonParser.parseReader(new InputStreamReader(stream));
            DataResult<T> result = codec.parse(JsonOps.INSTANCE, element);
            return result.resultOrPartial(error ->
                    StoneyCore.LOG.error("Failed to parse mob gear data {}: {}", fileId, error));
        } catch (Exception e) {
            StoneyCore.LOG.error("Failed to read mob gear data {}: {}", fileId, e.getMessage(), e);
            return Optional.empty();
        }
    }
}