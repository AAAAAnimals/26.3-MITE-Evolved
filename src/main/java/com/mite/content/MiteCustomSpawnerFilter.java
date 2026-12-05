package com.mite.content;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.CatSpawner;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTraderSpawner;
import net.minecraft.world.level.CustomSpawner;
import net.minecraft.world.level.levelgen.PatrolSpawner;
import net.minecraft.world.level.levelgen.PhantomSpawner;
import org.slf4j.Logger;

/**
 * R196 nt:149-235/aci:125-278 have no modern insomnia/patrol/trader producers.
 * Only omit a known exact vanilla producer whose primary type was physically
 * removed. Registered CAT, VillageSiege, mod classes/subclasses and order stay.
 * This is a construction-time snapshot, not an arbitrary mutable-list view.
 * Trader's own constructor/unique-seed request has already happened here.
 */
public final class MiteCustomSpawnerFilter {
    private static final Logger LOGGER = LogUtils.getLogger();
    private MiteCustomSpawnerFilter() {}

    enum Kind { PHANTOM, PILLAGER, CAT, TRADER }

    static Kind kindOf(Class<?> type) {
        if (type == PhantomSpawner.class) return Kind.PHANTOM;
        if (type == PatrolSpawner.class) return Kind.PILLAGER;
        if (type == CatSpawner.class) return Kind.CAT;
        if (type == WanderingTraderSpawner.class) return Kind.TRADER;
        return null;
    }

    private static EntityType<?> primaryType(Kind kind) {
        return switch (kind) {
            case PHANTOM -> EntityTypes.PHANTOM;
            case PILLAGER -> EntityTypes.PILLAGER;
            case CAT -> EntityTypes.CAT;
            case TRADER -> EntityTypes.WANDERING_TRADER;
        };
    }

    public static List<CustomSpawner> filter(List<CustomSpawner> original) {
        List<CustomSpawner> result = snapshotOmitting(original, spawner -> {
            Kind kind = kindOf(spawner == null ? null : spawner.getClass());
            if (kind == null || BuiltInRegistries.ENTITY_TYPE.getResourceKey(primaryType(kind)).isPresent()) return false;
            LOGGER.info("[MITE] omitting custom spawner {}: primary entity type physically removed; no subsequent spawner tick", spawner.getClass().getSimpleName());
            return true;
        });
        if (result != original) {
            LOGGER.info("[MITE] retained custom spawner snapshot: {}",
                    result.stream().map(s -> s == null ? "null" : s.getClass().getSimpleName()).toList());
        }
        return result;
    }

    /** Preserve original identity when unchanged; stable snapshot only on deletion. */
    static <T> List<T> snapshotOmitting(List<T> original, Predicate<? super T> omit) {
        List<T> result = null;
        for (int i = 0; i < original.size(); i++) {
            T item = original.get(i);
            if (omit.test(item)) {
                if (result == null) result = new ArrayList<>(original.subList(0, i));
            } else if (result != null) {
                result.add(item);
            }
        }
        return result == null ? original : Collections.unmodifiableList(result);
    }
}
