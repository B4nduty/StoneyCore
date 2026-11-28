package banduty.stoneycore.mobgear.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;

/**
 * Overrides an item's weight for certain mobs and/or while the mob is riding a certain vehicle.
 *
 * <pre>
 * { "mobs": ["minecraft:zombie"], "vehicles": ["minecraft:zombie_horse"], "weight": 40 }
 * </pre>
 *
 * <ul>
 *   <li>{@code mobs}: the rule only applies to these mobs. Empty means every mob.</li>
 *   <li>{@code vehicles}: the rule only applies while the mob is riding one of these. Empty means no vehicle filter.</li>
 *   <li>{@code riding}: {@code true} = riding anything, {@code false} = not riding. Ignored when {@code vehicles} is set.</li>
 *   <li>{@code weight}: the weight to use when the rule matches.</li>
 * </ul>
 */
public record MobGearWeightRule(List<ResourceLocation> mobs, List<ResourceLocation> vehicles,
                                Optional<Boolean> riding, int weight) {
    public static final Codec<MobGearWeightRule> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.listOf().optionalFieldOf("mobs", List.of()).forGetter(MobGearWeightRule::mobs),
            ResourceLocation.CODEC.listOf().optionalFieldOf("vehicles", List.of()).forGetter(MobGearWeightRule::vehicles),
            Codec.BOOL.optionalFieldOf("riding").forGetter(MobGearWeightRule::riding),
            MobGearEntryData.WEIGHT_CODEC.fieldOf("weight").forGetter(MobGearWeightRule::weight)
    ).apply(instance, MobGearWeightRule::new));

    /** True when the rule cares about what the mob is riding. Such rules beat plain per-mob rules. */
    public boolean hasMountCondition() {
        return !vehicles.isEmpty() || riding.isPresent();
    }

    /**
     * @param mobId     the mob's entity type id
     * @param vehicleId the entity type id of the mob's vehicle, or {@code null} when it is not riding
     */
    public boolean matches(ResourceLocation mobId, ResourceLocation vehicleId) {
        if (!mobs.isEmpty() && !mobs.contains(mobId)) return false;
        if (!vehicles.isEmpty()) return vehicleId != null && vehicles.contains(vehicleId);
        return riding.map(wantsRiding -> wantsRiding == (vehicleId != null)).orElse(true);
    }
}