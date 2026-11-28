package banduty.stoneycore.mobgear.data;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;

import java.util.List;

/**
 * One item's gear definition after all datapack layers have been merged.
 *
 * @param slot        the slot the item goes in ({@link EquipmentSlot#MAINHAND} for weapons)
 * @param mobs        mobs the item can spawn on; empty means every mob
 * @param weight      weight used when no rule matches
 * @param weightRules rules checked in order, see {@link #weightFor}
 */
public record MobGearEntry(EquipmentSlot slot, List<ResourceLocation> mobs, int weight,
                           List<MobGearWeightRule> weightRules) {

    public boolean appliesTo(ResourceLocation mobId) {
        return mobs.isEmpty() || mobs.contains(mobId);
    }

    /**
     * Resolves this item's weight for a mob, in this order:
     * <ol>
     *   <li>the first matching rule that names a vehicle or a riding state,</li>
     *   <li>the first matching rule that only names mobs,</li>
     *   <li>the entry's own {@link #weight()}.</li>
     * </ol>
     *
     * @param vehicleId entity type id of the mob's vehicle, or {@code null} when it is not riding
     */
    public int weightFor(ResourceLocation mobId, ResourceLocation vehicleId) {
        Integer mobDefault = null;
        for (MobGearWeightRule rule : weightRules) {
            if (!rule.matches(mobId, vehicleId)) continue;
            if (rule.hasMountCondition()) return rule.weight();
            if (mobDefault == null) mobDefault = rule.weight();
        }
        return mobDefault != null ? mobDefault : weight;
    }
}