package com.mite.content;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * R196 铁砧损伤（{@code amv} + {@code TileEntityAnvil}）：累积损伤 → 4 阶段（0..3），阶段 3 破坏。
 *
 * <ul>
 *   <li>{@code amv.getBaseDurabilityPerIngot():185-187} = 1600；</li>
 *   <li>{@code amv.getDurability():189-191} = {@code (int)(1600 × 31 × metal_type.durability)}；</li>
 *   <li>{@code amv.getDamageStage(damage):193-202}：{@code factor=damage/durability}；{@code ≥1.0→3}、{@code ≥0.8→2}、{@code ≥0.5→1}、否则 0；</li>
 *   <li>{@code amv.getMinimumDamageForStage(stage):204-220}（无表值时逐 damage 递增求首个达到该 stage 的值）；</li>
 *   <li>{@code TileEntityAnvil.addDamage:21-34}：{@code damage += amount}；stage==3 → 破坏且不掉落；否则 block metadata = {@code (metadata&3) | (stage<<2)}。</li>
 *   <li>{@code vc.a:30-43}：取走「消耗品修理」产物时，损伤 = 修理量 × 逐类比值（护甲/弓/钓竿/工具）。</li>
 * </ul>
 *
 * <p>端口已按 R196 注册 7 种金属铁砧（{@code MiteAnvilBlock.metalDurability()}）。
 */
public final class MiteAnvilDamage {
	private MiteAnvilDamage() {
	}

	/** R196 {@code amv.getBaseDurabilityPerIngot():185-187}。 */
	public static final int BASE_DURABILITY_PER_INGOT = 1600;

	/**
	 * R196 {@code vc.a:33}：{@code ratio_of_tool_to_armor = mattockIron.getMaxDamage(average) / ai.getMaxDamage(average)}。
	 *
	 * <p>派生（同式同物，端口同值）：{@code mattockIron} = {@code 4.0×4×8×100 = 12800}（{@code xj:38-39}，
	 * 部件 4（{@code ItemMattock:22-24}）、铁 8）；{@code ai}（铁靴）= {@code 4×8×2 = 64}（{@code wh:32-38}）
	 * → {@code 12800/64 = 200}。
	 */
	public static final int RATIO_TOOL_TO_ARMOR = 200;

	/**
	 * R196 {@code vc.a:34}：{@code ratio_of_tool_to_bow = shovelMithril.getMaxDamage(average) / bowMithril.getMaxDamage(average)}。
	 *
	 * <p>派生：{@code shovelMithril} = {@code 4.0×1×64×100 = 25600}（{@code ItemShovel:22-24} 部件 1、秘银 64）；
	 * {@code bowMithril} = 128（{@code wp:19}）→ {@code 25600/128 = 200}。
	 */
	public static final int RATIO_TOOL_TO_BOW = 200;

	/** R196 {@code wp:19}：弓基础耐久——秘银 128、古金属 64、其余 32。 */
	public static final int BOW_MITHRIL_DURABILITY = 128;

	/** R196 {@code amv.a:4} 损伤阶段名称（0/1/2；R196 键为 {@code intact/slightlyDamaged/veryDamaged}）。 */
	public static final String[] STAGE_NAMES = {"intact", "slightly_damaged", "very_damaged"};

	/**
	 * R196 {@code vc.a:30-43}：把「本次修理量」换算为铁砧损伤。
	 *
	 * <pre>
	 * int anvil_damage_from_repair = input.damage - result.damage;
	 * if (item instanceof wh)       anvil_damage_from_repair *= ratio_of_tool_to_armor;       // 护甲
	 * else if (item instanceof wp)  anvil_damage_from_repair *= ratio_of_tool_to_bow;         // 弓
	 * else if (item instanceof xv)  anvil_damage_from_repair *= ratio_of_tool_to_armor / 9;   // 钓竿
	 * else if (!(item instanceof xj)) error;                                                  // 工具：×1
	 * </pre>
	 *
	 * @param result         取走的产物（R196 {@code par2ItemStack}，其 item 决定比值）
	 * @param repairedAmount R196 {@code total_amount_repaired}（槽 0 修理前损伤 − 产物损伤）
	 */
	public static int repairDamage(ItemStack result, int repairedAmount) {
		if (repairedAmount <= 0) {
			return 0;
		}

		Item item = result.getItem();
		int damage = repairedAmount;

		if (isHumanoidArmor(item)) {
			damage *= RATIO_TOOL_TO_ARMOR;
		} else if (item instanceof BowItem) {
			damage *= RATIO_TOOL_TO_BOW;
		} else if (item instanceof FishingRodItem) {
			damage *= RATIO_TOOL_TO_ARMOR / 9;
		}

		return damage;
	}

	/** R196 {@code item instanceof wh}（人类护甲基类）：按 {@code EQUIPPABLE} 槽位类型判定（排除马铠 {@code BODY}）。 */
	private static boolean isHumanoidArmor(Item item) {
		var equippable = item.components().get(DataComponents.EQUIPPABLE);
		return equippable != null && equippable.slot().getType() == EquipmentSlot.Type.HUMANOID_ARMOR;
	}

	/** R196 {@code amv.getDurability():189-191}。 */
	public static int durability(int metalDurability) {
		return (int) (BASE_DURABILITY_PER_INGOT * 31 * metalDurability);
	}

	/** R196 {@code amv.getDamageStage(damage):193-202}（0..3）。 */
	public static int damageStage(int damage, int durability) {
		float damageFactor = (float) damage / durability;

		if (damageFactor >= 1.0F) {
			return 3;
		}

		if (damageFactor >= 0.8F) {
			return 2;
		}

		return damageFactor >= 0.5F ? 1 : 0;
	}

	/** R196 {@code amv.getMinimumDamageForStage(stage):208-220}（无表值分支：逐 damage 递增）。 */
	public static int minimumDamageForStage(int stage, int durability) {
		int damage = 0;

		while (damageStage(damage, durability) < stage) {
			damage++;
		}

		return damage;
	}
}
