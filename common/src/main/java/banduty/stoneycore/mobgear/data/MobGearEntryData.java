package banduty.stoneycore.mobgear.data;

import com.mojang.serialization.Codec;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;

/**
 * Fields shared by every mob gear JSON file (weapon, armor and attachment).
 *
 * <p>Weights are plain integers. An item's chance of being picked is its weight divided by the sum of the
 * weights of every item that is eligible for that mob (and mount) in that slot. A weight of 0 removes the item.
 */
public interface MobGearEntryData {
    /** Weight used when no file and no rule says otherwise. */
    int DEFAULT_WEIGHT = 1;

    Codec<Integer> WEIGHT_CODEC = Codec.intRange(0, 1_000_000);

    /** Mobs this item can spawn on. Empty means every mob. */
    List<ResourceLocation> mobs();

    /** Default weight. Empty means "not specified", so lower-priority datapacks keep theirs. */
    Optional<Integer> weight();

    /** Weight overrides that depend on the mob and on what it is riding. */
    List<MobGearWeightRule> weightRules();

    /** Discard the mobs, weight and weight rules coming from lower-priority datapacks. */
    boolean replace();
}