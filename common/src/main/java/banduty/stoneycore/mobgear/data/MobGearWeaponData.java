package banduty.stoneycore.mobgear.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;

public record MobGearWeaponData(List<ResourceLocation> mobs, Optional<Integer> weight,
                                List<MobGearWeightRule> weightRules, boolean replace) implements MobGearEntryData {
    public static final Codec<MobGearWeaponData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.listOf().optionalFieldOf("mobs", List.of()).forGetter(MobGearWeaponData::mobs),
            WEIGHT_CODEC.optionalFieldOf("weight").forGetter(MobGearWeaponData::weight),
            MobGearWeightRule.CODEC.listOf().optionalFieldOf("weight_rules", List.of()).forGetter(MobGearWeaponData::weightRules),
            Codec.BOOL.optionalFieldOf("replace", false).forGetter(MobGearWeaponData::replace)
    ).apply(instance, MobGearWeaponData::new));
}