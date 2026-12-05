package com.mite.content;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * R196 金属桶/容器（{@code wr extends ItemVessel}）判定与「配方是否含容器组件」。
 *
 * <p>canonical：
 * <ul>
 *   <li>{@code wr.java:3} {@code public class wr extends ItemVessel}；{@code yc.java:66-68} 注册铁桶为 {@code wr}，
 *       {@code yc.java:368-...} 注册铜/银/金/秘铁/艾德曼/古金属桶（空/水/岩浆/牛奶/石）。</li>
 *   <li>{@code RecipeHelper.java:84}：{@code output_item.getClass() == wr.class && hasAsComponent(recipe, wr.class)}
 *       才**豁免**工具台硬度；{@code RecipeHelper.java:125-136} 的 {@code hasAsComponent(recipe, Class)}
 *       按**组件物品的 class 精确相等**判定。</li>
 * </ul>
 *
 * <p>现代映射（**仅已证**）：{@code minecraft:bucket} / {@code water_bucket} / {@code lava_bucket} /
 * 铁桶及其水/岩浆内容对应 {@code wr}；牛奶桶为 {@code yi}，不属于精确wr类。
 * （{@code powder_snow_bucket} / {@code axolotl_bucket} / {@code cod_bucket} 等，及任何非上述桶）
 * **无可靠 wr 映射 → 不当作 vessel**（具名未完成，不猜）。
 */
public final class MiteVessels {
	private MiteVessels() {
	}

	private static boolean isMappedVesselPath(String path) {
		return path.equals("bucket")
				|| path.equals("water_bucket")
				|| path.equals("lava_bucket");
	}

	/** 该物品是否为已证 R196 {@code wr}（金属桶）对应的现代物品。 */
	public static boolean isVessel(Item item) {
		// yc古金属/金属桶由wr构造，但牛奶是yi extends ItemVessel，不满足精确wr.class条件。
		if (item instanceof MiteAncientMetalBucket bucket) {
			return bucket.content() != MiteAncientMetalBucket.Content.MILK;
		}
		Identifier id = BuiltInRegistries.ITEM.getKey(item);

		if (id == null || !"minecraft".equals(id.getNamespace())) {
			return false;
		}

		return isMappedVesselPath(id.getPath());
	}

	public static int metalTier(ItemStack stack) {
		if (stack.getItem() instanceof MiteAncientMetalBucket bucket) {
			return bucket.metal().tier();
		}
		return MiteToolTable.IRON;
	}

	public static boolean isVessel(ItemStack stack) {
		return !stack.isEmpty() && isVessel(stack.getItem());
	}

	/**
	 * 对应 canonical {@code RecipeHelper.hasAsComponent(recipe, wr.class)}：配方任一 {@link Ingredient}
	 * （现代 {@code recipe.value().placementInfo().ingredients()}）能接受已证 vessel 物品时返回 true。
	 * {@code recipe} 为 null（未知/客户端）时返回 false（= 不豁免，与「未证桶组件则不豁免」一致）。
	 */
	public static boolean recipeHasVesselComponent(RecipeHolder<CraftingRecipe> recipe) {
		if (recipe == null) {
			return false;
		}

		for (Ingredient ingredient : recipe.value().placementInfo().ingredients()) {
			if (ingredient.items().anyMatch(holder -> isVessel(holder.value()))) {
				return true;
			}
		}

		return false;
	}
}
