package com.mite.content;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** R196 RecipesMITE.addFurnaceRecipes:324-353、yc:1787-1795；只映射原版明确配方。 */
public final class MiteSmelting {
	private MiteSmelting() { }

	/** aab.doesSmeltingRecipeExistFor：槽位准入只查配方存在，不检查当前数量或燃料。 */
	public static boolean hasRecipe(ItemStack input) {
		return !input.isEmpty() && !result(input.copyWithCount(4), 4).isEmpty();
	}

	/** asg.canSmelt / asg.b / BlockFurnaceClay：本表方块输入全为大型物品。 */
	public static boolean canInsert(net.minecraft.world.level.block.Block furnace, ItemStack input) {
		return hasRecipe(input) && !MiteFurnaceItems.rejectsLargeItem(furnace, input);
	}

	/**
	 * canonical {@code vp:103-105} {@code canPlayerAddItemToSmelt(item)}：
	 * {@code areSkillsEnabled() ? player.hasAnyOfTheseSkillsets(asg.getSkillsetsThatCanSmelt(item)) : true}
	 * —— 技能关闭**恒 true**（无门）；开启时需命中该物品的熔炼技能集（{@code asg:228-250} 映射）。
	 *
	 * <p>用于**两处**入口（canonical 同源）：① {@code we.a:67-84} 输入槽手动放入（端口 {@code FurnaceInputSlotMixin}）；
	 * ② {@code vp.b:120-124} 快捷搬运（shift-click，**含合并进已有栈**）→ 端口 {@code AbstractFurnaceMenuMixin.canSmelt}
	 * （现代 {@code quickMoveStack:101} 唯一调用点）⇒ 门失败时现代走 {@code else if (isFuel)}/背包分支，与 canonical 分流一致。
	 */
	public static boolean canPlayerAddItemToSmelt(net.minecraft.world.entity.player.Player player, ItemStack input) {
		if (!(player instanceof com.mite.player.MitePlayerData data)
				|| !(player.level() instanceof net.minecraft.server.level.ServerLevel server)
				|| !MiteSkillSettings.of(server).skillsEnabled()) {
			return true;
		}

		return MiteCraftingQuality.hasAnyOfTheseSkillsets(data, MiteSkillsets.smeltSkillsetFor(input));
	}

	public static ItemStack result(ItemStack input, int heat) {
		if (input.isEmpty() || heat < MiteFurnaceHeat.requiredHeat(input)) return ItemStack.EMPTY;
		String id = BuiltInRegistries.ITEM.getKey(input.getItem()).toString();
		if (id.equals("minecraft:sand")) {
			return input.getCount() < 4 ? ItemStack.EMPTY : stack(heat == 1 ? "minecraft:sandstone" : "minecraft:glass", 1);
		}
		String output = switch (id) {
			case "minecraft:sandstone" -> "minecraft:glass";
			case "minecraft:clay_ball" -> "minecraft:brick";
			case "minecraft:clay" -> "minecraft:terracotta";
			case "minecraft:cactus" -> "minecraft:green_dye";
			case "minecraft:oak_log", "minecraft:spruce_log", "minecraft:birch_log", "minecraft:jungle_log" -> "minecraft:charcoal";
			case "minecraft:netherrack" -> "minecraft:nether_brick";
			case "minecraft:coal_ore" -> "minecraft:coal";
			case "minecraft:redstone_ore" -> "minecraft:redstone";
			case "minecraft:lapis_ore" -> "minecraft:lapis_lazuli";
			case "minecraft:nether_quartz_ore" -> "minecraft:quartz";
			// GD-8/R11 residue cleanup (2026-10-16, G1 O-025): the vanilla `minecraft:copper_ore`/`minecraft:copper_ingot`
			// pair is physically removed (remove_blocks/remove_items) => this case is unreachable dead code.
			case "mite:copper_ore" -> "mite:copper_ingot";
			case "mite:silver_ore" -> "mite:silver_ingot";
			case "minecraft:iron_ore" -> "minecraft:iron_ingot";
			case "mite:mithril_ore" -> "mite:mithril_ingot";
			case "mite:adamantium_ore" -> "mite:adamantium_ingot";
			// RecipesMITE:341 / aab:25-35 key by id14, including BlockGoldOre subtype2.
			case "minecraft:gold_ore", "mite:nether_gold_ore" -> "minecraft:gold_ingot";
			case "minecraft:emerald_ore" -> "minecraft:emerald";
			case "minecraft:diamond_ore" -> "minecraft:diamond";
			// 熟食分支 = 共享表（见 cookedVariant）：porkchop/cod/beef/chicken/mutton/potato/dough/worm
			// + R196 大鱼载体 mite:fish_large_raw → mite:fish_large_cooked（canonical yc:973/974）。
			default -> cookedVariant(id);
		};
		return output == null ? ItemStack.EMPTY : stack(output,
				id.equals("minecraft:redstone_ore") || id.equals("minecraft:lapis_ore") ? 4 : 1);
	}

	/**
	 * R196 {@code xx.setCookingResult}（{@code yc:1787-1795}）的 raw → cooked 映射（**火焰破坏路径**用）：
	 * {@code xx.getItemProducedWhenDestroyed:114-124} 在 {@code damage_source.m()/*fire*} == true 时返回
	 * {@code new ye(cooked_item, count)}。
	 * <p>表体 = {@link #cookedVariant(String)}（**与熔炉路径共用同一张表**，D-0009/O-037 单源化）。
	 */
	public static ItemStack cookedByFire(ItemStack input) {
		if (input.isEmpty()) {
			return ItemStack.EMPTY;
		}

		String id = BuiltInRegistries.ITEM.getKey(input.getItem()).toString();
		String output = cookedVariant(id);
		return output == null ? ItemStack.EMPTY : stack(output, input.getCount());
	}

	/** xx:100-112: cooked peers retain the reverse association and burn at progress 100. */
	public static boolean hasUncookedPeer(ItemStack input) {
		if (input.isEmpty()) return false;
		String id = BuiltInRegistries.ITEM.getKey(input.getItem()).toString();
		return switch (id) {
			case "minecraft:cooked_porkchop", "minecraft:cooked_cod", "mite:fish_large_cooked",
				"minecraft:cooked_beef", "minecraft:cooked_chicken", "minecraft:cooked_mutton",
				"minecraft:baked_potato", "minecraft:bread", "mite:worm_cooked" -> true;
			default -> false;
		};
	}

	/**
	 * R196 {@code xx.setCookingResult}（{@code yc:1787-1795}）的 raw → cooked **唯一表**（熔炉路径与火焰破坏路径共用；
	 * 单源以避免两表漂移 —— 见 D-0009 / O-037）。
	 *
	 * <pre>
	 * yc:1787 as/at   = porkchopRaw/porkchopCooked (xp 3)
	 * yc:1788 aW/aX   = fishRaw/fishCooked       (xp 3)
	 * yc:1789 bk/bl   = beefRaw/beefCooked       (xp 4)
	 * yc:1790 bm/bn   = chickenRaw/chickenCooked (xp 3)
	 * yc:1791 lambchopRaw/lambchopCooked         (xp 2)
	 * yc:1792 fishLargeRaw/fishLargeCooked       (xp 4)   ← 端口载体 mite:fish_large_raw/_cooked (ids 973/974)
	 * yc:1793 bN/bO   = potato/bakedPotato       (xp 0)
	 * yc:1794 dough/W = dough/bread              (xp 0)
	 * yc:1795 wormRaw/wormCooked                 (xp 0)
	 * </pre>
	 * <b>已移除 id 禁入</b>：`minecraft:salmon`/`cooked_salmon` 由 MITE 注销（`remove_items.txt:951,233`）⇒
	 * 本表**不得**出现（R196 大鱼 = ids 973/974，载体 `mite:fish_large_raw/_cooked`）。
	 */
	private static String cookedVariant(String id) {
		return switch (id) {
			case "minecraft:porkchop" -> "minecraft:cooked_porkchop";
			case "minecraft:cod" -> "minecraft:cooked_cod";
			case "mite:fish_large_raw" -> "mite:fish_large_cooked";
			case "minecraft:beef" -> "minecraft:cooked_beef";
			case "minecraft:chicken" -> "minecraft:cooked_chicken";
			case "minecraft:mutton" -> "minecraft:cooked_mutton";
			case "minecraft:potato" -> "minecraft:baked_potato";
			case "mite:dough" -> "minecraft:bread";
			case "mite:worm_raw" -> "mite:worm_cooked";
			default -> null;
		};
	}

	/** R196 {@code ItemMeat}（{@code xx} 子类）判定 —— 用于火焰烹煮的 {@code imported.random.sizzle}（{@code ss:446-448}）。 */
	public static boolean isMeat(ItemStack raw) {
		ItemStack cooked = cookedByFire(raw);
		if (cooked.isEmpty()) {
			return false;
		}

		Identifier id = BuiltInRegistries.ITEM.getKey(cooked.getItem());
		if (id == null) return false; // OPT-14: compare namespace/path, no string building
		String ns = id.getNamespace(), path = id.getPath();
		return ns.equals("minecraft") ? path.startsWith("cooked_") : ns.equals("mite") && path.equals("worm_cooked");
	}

	private static ItemStack stack(String id, int count) {
		net.minecraft.world.item.Item item = BuiltInRegistries.ITEM.getValue(Identifier.parse(id));

		// 26.3 适配：`getValue` 对已物理注销的 id 返回 null（旧写法 new ItemStack(null, count) 会崩）；
		// 该 id 已非 R196 内容，退化为空栈（调用方以 ItemStack.EMPTY 语义处理）。
		return item == null ? ItemStack.EMPTY : new ItemStack(item, count);
	}

	/** vq.b→ye.getExperienceReward：yc.setXPReward / yc:1787-1795 / xl:55-56。 */
	public static int experienceReward(ItemStack output, int quantity) {
		Identifier outputId = BuiltInRegistries.ITEM.getKey(output.getItem());

		// 26.3 适配：已物理注销的物品取不到键（getKey 返回 null）⇒ 无 R196 经验奖励表项。
		if (outputId == null) {
			return 0;
		}

		int perItem = switch (outputId.toString()) {
			case "minecraft:diamond" -> 30;
			// GD-8/R11 residue cleanup: `minecraft:copper_ingot` dropped (removed id => dead key).
			case "minecraft:iron_ingot", "mite:copper_ingot", "minecraft:quartz" -> 10;
			case "minecraft:gold_ingot", "minecraft:emerald", "mite:ancient_metal_ingot" -> 20;
			case "mite:silver_ingot" -> 15;
			case "mite:mithril_ingot" -> 40;
			case "mite:adamantium_ingot" -> 100;
			case "minecraft:redstone", "minecraft:lapis_lazuli" -> 5;
			case "minecraft:cooked_porkchop", "minecraft:cooked_cod", "minecraft:cooked_chicken" -> 3;
			case "minecraft:cooked_beef", "mite:fish_large_cooked" -> 4;   // yc:1789/1792（大鱼载体，非已移除的 salmon）
			case "minecraft:cooked_mutton" -> 2;
			default -> 0;
		};
		return perItem * quantity;
	}
}
