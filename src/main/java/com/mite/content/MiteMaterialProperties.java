package com.mite.content;

import java.util.Collection;

/**
 * R196 material properties -- the single source of truth for acid and fire-harm flags, shared by item and block
 * damage consumers. Acid defaults true; fire damage defaults false. Individual R196 material builders override those
 * defaults, and item checks use ANY material in the complete item material list.
 *
 * <p><b>Canonical semantics (verified against {@code reference/MITE-R196-verified-src}, 2026-10-16)</b>
 * <ul>
 *   <li>{@code akc:131} -- {@code private boolean is_harmed_by_acid = true;} so the DEFAULT is TRUE.</li>
 *   <li>{@code akc:679-681} -- the only real writer: {@code setHarmedByAcid(boolean)}.</li>
 *   <li>{@code akc:302-305} -- {@code setMetal(boolean is_harmed_by_acid)} forwards to it; therefore
 *       {@code setMetal(true)} = harmed, {@code setMetal(false)} = NOT harmed.</li>
 *   <li>{@code akc:316-320} -- {@code setRockyMineral(boolean)} ALSO sets {@code setHarmedByAcid(false)}; this is why
 *       flint and obsidian are NOT acid-harmed (they call {@code setRockyMineral()}, see {@code akc:13} and
 *       {@code akc:15}) even though they never call {@code setMetal}.</li>
 *   <li>{@code akc:196-204} -- {@code setLiquid(...)} also sets {@code setHarmedByAcid(false)}.</li>
 *   <li>{@code akc:270-272} -- the getter; {@code akc:614-625} --
 *       {@code doesMaterialListContainMaterialThatIsHarmedByAcid(list)} = ANY material in the list is harmed;
 *       {@code yc:1719-1720} -- an item's {@code isHarmedByAcid()} delegates to that any-of over its material list.</li>
 * </ul>
 *
 * <p><b>Arrow composition (important, verified)</b>: {@code ItemArrow:12-13} builds every arrow with
 * {@code super(par1, akc.d, ...)} (the wooden base material {@code akc.d}, which keeps the DEFAULT true) and then
 * {@code addMaterial(arrowhead_material)}; {@code yc:1425-1427}/{@code :1430-1443} make that list
 * {@code {akc.d, head}}. With the any-of rule of {@code yc:1719} an arrow is therefore acid-harmed <b>whatever its
 * arrowhead material is</b> -- the wooden base material alone makes the list contain a harmed material. Use
 * {@link #isArrowAcidHarmed(String)} for that composition instead of hand-rolling the per-head lookup.
 *
 * <p>Consumers must call this class rather than re-listing values; a second list anywhere is a drift bug.
 */
public final class MiteMaterialProperties {
    private MiteMaterialProperties() {
    }

    /** R196 material name used by an arrow whose base/handle material is wood ({@code akc.d}, default acid-harmed). */
    public static final String WOOD = "wood";

    private static final java.util.Set<String> FIRE_HARMED = java.util.Set.of(
            "leather", "wood", "grass", "tree_leaves", "plants", "vine", "sponge", "cloth", "carpet", "tnt",
            "ice", "snow", "crafted_snow", "cactus", "pumpkin", "web", "milk", "water", "ice_cream",
            "chicken_soup", "vegetable_soup", "cream_of_mushroom_soup", "cream_of_vegetable_soup", "pumpkin_soup",
            "mushroom_stew", "beef_stew", "mashed_potato", "sorbet", "salad", "fruit", "vegetable", "meat", "bread", "desert", "pie",
            "porridge", "cereal", "sugar", "cheese", "flour", "dough", "seed", "paper", "manure", "coal",
            "feather", "gunpowder", "slime", "dye", "silk", "vinyl");
    private static final java.util.Set<String> FIRE_DOUSE = java.util.Set.of(
            "water", "milk", "ice", "snow", "crafted_snow", "ice_cream", "chicken_soup", "vegetable_soup",
            "cream_of_mushroom_soup", "cream_of_vegetable_soup", "pumpkin_soup");

    /** R196 akc.isHarmedByFire(): default false; true only for explicit material flags and fire-dousing liquids. */
    public static boolean isHarmedByFire(String material) {
        return material != null && FIRE_HARMED.contains(material.trim().toLowerCase(java.util.Locale.ROOT));
    }

    /** R196 akc.canDouseFire(): the material-level extinguisher flag. */
    public static boolean canDouseFire(String material) {
        return material != null && FIRE_DOUSE.contains(material.trim().toLowerCase(java.util.Locale.ROOT));
    }

    /**
     * Per-material R196 {@code is_harmed_by_acid}. Values are the arrowhead materials of
     * {@code ItemArrow.material_types} (verbatim {@code ItemArrow:6}) plus the materials the block side derives.
     * Every {@code false} entry is cited to the builder that clears the flag.
     */
    // setMetal(true) -> akc:16-18,20-25
    private static final String[] METAL_HARMED = {"copper", "silver", "rusted_iron", "iron", "ancient_metal"};
    // setMetal(false) -> akc:19 (gold), akc:26 (mithril), akc:27-32 (adamantium)
    private static final String[] METAL_SAFE = {"gold", "mithril", "adamantium"};
    // setRockyMineral()/setRockyMineral(true) also clears the flag (akc:316-320); EVERY such declaration in the
    // canonical file: flint akc:13, stone akc:14, obsidian akc:15, netherrack akc:33-37, glass akc:40 (akc.s),
    // quartz akc:41, emerald akc:42, diamond akc:43, redstone akc:46, redstone_light akc:59 (akc.t),
    // coral akc:61 (akc.v), lapis_lazuli akc:103, glowstone akc:107.
    // 2026-10-16 fix (b11.19 GATE-2 red R196BlockDissolveCheck "diamond_block expected -1,-1 got -1,400"): the first
    // version of this table listed only four rocky materials, so diamond/emerald/quartz/... fell through to the
    // canonical DEFAULT true and diamond blocks were wrongly acid-harmed -- a real regression the guard caught.
    private static final String[] ROCKY_SAFE = {"flint", "obsidian", "stone", "netherrack", "glass", "quartz",
            "emerald", "diamond", "redstone", "redstone_light", "coral", "lapis_lazuli", "lapis", "glowstone"};

    /**
     * R196 {@code akc.is_harmed_by_acid()} for a material name. Unknown names return the canonical DEFAULT
     * ({@code true}, {@code akc:131}) rather than a guess -- callers needing strictness can compare against
     * {@link #isKnownMaterial(String)}.
     */
    public static boolean isHarmedByAcid(String material) {
        if (material == null) {
            return true; // canonical default
        }
        String m = material.trim().toLowerCase(java.util.Locale.ROOT);
        for (String s : METAL_SAFE) {
            if (s.equals(m)) {
                return false; // setMetal(false)
            }
        }
        for (String s : ROCKY_SAFE) {
            if (s.equals(m)) {
                return false; // setRockyMineral()
            }
        }
        return true; // setMetal(true) metals, wood/leather/... and the canonical default
    }

    /** True when this material name is covered by the explicit table above (only used for diagnostics). */
    public static boolean isKnownMaterial(String material) {
        if (material == null) {
            return false;
        }
        String m = material.trim().toLowerCase(java.util.Locale.ROOT);
        for (String s : METAL_HARMED) {
            if (s.equals(m)) {
                return true;
            }
        }
        for (String s : METAL_SAFE) {
            if (s.equals(m)) {
                return true;
            }
        }
        for (String s : ROCKY_SAFE) {
            if (s.equals(m)) {
                return true;
            }
        }
        return WOOD.equals(m);
    }

    /**
     * Canonical {@code akc:614-625} / {@code yc:1719-1720}: an item is acid-harmed when ANY material of its material
     * list is. The R196 list is never empty for real items ({@code akc:615-616} raises an error otherwise), so an
     * empty list is reported as {@code false} here without inventing a material.
     */
    public static boolean doesMaterialListContainHarmedMaterial(Collection<String> materials) {
        if (materials == null) {
            return false;
        }
        for (String material : materials) {
            if (isHarmedByAcid(material)) {
                return true;
            }
        }
        return false;
    }

    /**
     * The R196 answer for an arrow with this arrowhead material: {@code ItemArrow:12-13} puts the wooden base
     * material {@code akc.d} into the arrow's material list next to the head, and wood keeps the DEFAULT true, so the
     * any-of rule makes EVERY R196 arrow acid-harmed. Kept as an explicit helper so a consumer cannot "optimize" this
     * into a per-head lookup (which would be a behaviour deviation).
     */
    public static boolean isArrowAcidHarmed(String arrowheadMaterial) {
        return doesMaterialListContainHarmedMaterial(java.util.List.of(WOOD, arrowheadMaterial == null ? WOOD : arrowheadMaterial));
    }
}
