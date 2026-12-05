package com.mite.content;

import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

/** R196 aqz:9-20,28-299,371; bdc:203-205. */
public final class MiteMiningFeedback {
    private MiteMiningFeedback() {}

    public record HitSound(SoundEvent event, float volume, float pitch) {}

    private static HitSound legacy(String family, float volume, float pitch) {
        return new HitSound(SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("mite", "mining.step." + family)),
                (volume + 1.0F) / 8.0F, pitch * 0.5F);
    }

    private static final HitSound STONE = legacy("stone", 1.0F, 1.0F);
    private static final HitSound METAL = legacy("stone", 1.0F, 1.5F);
    private static final HitSound ANVIL = legacy("stone", 0.3F, 1.0F);
    private static final HitSound WOOD = legacy("wood", 1.0F, 1.0F);
    private static final HitSound GRAVEL = legacy("gravel", 1.0F, 1.0F);
    private static final HitSound GRASS = legacy("grass", 1.0F, 1.0F);
    private static final HitSound CLOTH = legacy("cloth", 1.0F, 1.0F);
    private static final HitSound SAND = legacy("sand", 1.0F, 1.0F);
    private static final HitSound SNOW = legacy("snow", 1.0F, 1.0F);
    private static final HitSound LADDER = legacy("ladder", 1.0F, 1.0F);

    public static HitSound hitSound(BlockState state) {
        var projection = MiteCanonicalLightProjection.project(state);
        if (projection.verifiedLightFacts()) {
            HitSound sound = forCanonicalId(projection.canonicalIds().getFirst());
            // A many-to-one light projection does not imply that the original sounds agree.
            if (projection.canonicalIds().stream().allMatch(id -> forCanonicalId(id) == sound)) return sound;
        }
        // Metadata introduced after R196 can still be carried by an unchanged block family.
        BlockState base = state.getBlock().defaultBlockState();
        if (base != state) {
            var fallback = MiteCanonicalLightProjection.project(base);
            if (fallback.verifiedLightFacts()) {
                HitSound sound = forCanonicalId(fallback.canonicalIds().getFirst());
                if (fallback.canonicalIds().stream().allMatch(id -> forCanonicalId(id) == sound)) return sound;
            }
        }
        SoundType modern = state.getSoundType();
        return new HitSound(modern.getHitSound(), (modern.getVolume() + 1.0F) / 8.0F, modern.getPitch() * 0.5F);
    }

    private static HitSound forCanonicalId(int id) {
        return switch (id) {
            case 5, 17, 47, 50, 51, 53, 54, 58, 63, 64, 68, 69, 72, 75, 76, 85, 86, 91, 93, 94,
                    96, 103, 107, 125, 126, 127, 134, 135, 136, 143, 146, 147, 148, 149, 150, 151, 154, 246 -> WOOD;
            case 3, 13, 60, 82 -> GRAVEL;
            case 2, 6, 18, 31, 32, 37, 38, 39, 40, 46, 59, 83, 104, 105, 106, 110, 111, 141,
                    142, 170, 234, 235, 236, 237, 238, 249 -> GRASS;
            case 19, 35, 81, 92, 99, 100, 171 -> CLOTH;
            case 12, 88 -> SAND;
            case 78, 80 -> SNOW;
            case 65 -> LADDER;
            case 27, 28, 41, 42, 52, 57, 66, 71, 101, 133, 152, 157, 199,
                    204, 205, 206, 207, 208, 209, 210, 211, 212, 213, 214, 215, 216, 217,
                    239, 240, 241, 242, 243, 244, 252, 253, 255 -> METAL;
            case 145, 229, 230, 231, 232, 233, 254 -> ANVIL;
            default -> STONE;
        };
    }
}
