package banduty.stoneycore.mobgear.data;

import banduty.stoneycore.datagen.MobGearDataProvider;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Describes who an item is for and how likely it is, for use with {@link MobGearDataProvider}.
 *
 * <pre>{@code
 * // Never on foot, 40 against a default of 1 for the other items while on a zombie horse.
 * MobGearSpec.of(ZOMBIES).weight(0).whenRiding(ZOMBIE_HORSE, 40)
 * }</pre>
 *
 * Every rule is limited to the mobs given to {@link #of}, so the same item can be registered for
 * several mob groups with different weights. Without {@link #weight} the on-foot weight is 1.
 */
public final class MobGearSpec {
    private final List<ResourceLocation> mobs;
    private final List<MobGearWeightRule> rules = new ArrayList<>();
    private boolean replace;

    private MobGearSpec(List<ResourceLocation> mobs) {
        this.mobs = List.copyOf(mobs);
    }

    /** An empty list means every mob. */
    public static MobGearSpec of(List<ResourceLocation> mobs) {
        return new MobGearSpec(mobs);
    }

    /** Weight for these mobs when no mount rule matches (that includes not riding anything). */
    public MobGearSpec weight(int weight) {
        rules.add(new MobGearWeightRule(mobs, List.of(), Optional.empty(), weight));
        return this;
    }

    /** Weight while riding one of {@code vehicles}. Beats {@link #weight}. */
    public MobGearSpec whenRiding(List<ResourceLocation> vehicles, int weight) {
        if (vehicles.isEmpty()) {
            throw new IllegalArgumentException("whenRiding needs at least one vehicle, use whenRidingAnything instead");
        }
        rules.add(new MobGearWeightRule(mobs, List.copyOf(vehicles), Optional.empty(), weight));
        return this;
    }

    /** Weight while riding any vehicle at all. */
    public MobGearSpec whenRidingAnything(int weight) {
        rules.add(new MobGearWeightRule(mobs, List.of(), Optional.of(true), weight));
        return this;
    }

    /** Weight while not riding anything. */
    public MobGearSpec whenNotRiding(int weight) {
        rules.add(new MobGearWeightRule(mobs, List.of(), Optional.of(false), weight));
        return this;
    }

    /** Discard what lower-priority datapacks said about this item. */
    public MobGearSpec replace(boolean replace) {
        this.replace = replace;
        return this;
    }

    public List<ResourceLocation> mobs() {
        return mobs;
    }

    public List<MobGearWeightRule> rules() {
        return List.copyOf(rules);
    }

    public boolean replacing() {
        return replace;
    }
}