package com.mite.content;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/**
 * R196 铁砧物品（{@code zh} ItemBlock；{@code amv} 的掉落物）：可损坏（耐久 = 铁砧耐久）、单堆叠、
 * 名称随损伤阶段变化。
 *
 * <ul>
 *   <li>{@code amv:17} {@code setMaxStackSize(1)}；</li>
 *   <li>{@code amv:222-226} {@code dropBlockAsEntityItem(info.setDamage(tile_entity_anvil.damage))}——掉落携带累积损伤；</li>
 *   <li>{@code amv:4} {@code a = {"intact","slightlyDamaged","veryDamaged"}}——按损伤阶段取名称；</li>
 *   <li>{@code amv:110-114} {@code getItemStacks} 给出 0/1/2 三种磨损子类型。</li>
 * </ul>
 */
public class MiteAnvilItem extends BlockItem {
	private final String metal;

	public MiteAnvilItem(Block block, String metal, int metalDurability, Properties properties) {
		super(block, properties.durability(MiteAnvilDamage.durability(metalDurability)).stacksTo(1));
		this.metal = metal;
	}

	/** R196 {@code amv.a}：按损伤阶段（0/1/2）取名称（阶段 3 已破坏，取最重档）。 */
	@Override
	public Component getName(ItemStack stack) {
		int stage = Math.min(MiteAnvilDamage.damageStage(stack.getDamageValue(), stack.getMaxDamage()),
				MiteAnvilDamage.STAGE_NAMES.length - 1);
		return Component.translatable("block.mite." + this.metal + "_anvil." + MiteAnvilDamage.STAGE_NAMES[stage]);
	}
}
