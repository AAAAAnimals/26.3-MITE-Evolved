package com.mite.content;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * R196 工具格挡：{@code xj}（工具基类）恒为“右键格挡”——
 * <ul>
 *   <li>{@code xj.getItemInUseAction:215-217} 返回 {@code EnumItemInUseAction.BLOCK}；</li>
 *   <li>{@code xj.canBlock:52} = true（所有工具均可格挡）；</li>
 *   <li>{@code xj.onItemRightClick:224-229}：{@code if (canBlock()) { player.setHeldItemInUse(); return true; }}；</li>
 *   <li>{@code xj.d_:220-222}：使用时长 72000。</li>
 *   <li>消费者 {@code uf.bv():202-204} = {@code br() && 手持物品 use-action == BLOCK}；
 *       {@code uf.br():173} = 存在“使用中的物品”（现代 {@code isUsingItem}）。</li>
 * </ul>
 *
 * <p>现代 {@code Item} 无“工具右键格挡”：移植侧 {@code ItemBlockingMixin} 对 MITE 工具补
 * {@code use()}（进入使用态）+ {@code getUseDuration}=72000 + {@code getUseAnimation=BLOCK}，
 * 使 {@code isUsingItem()} 与格挡动作生效；减伤与工具耐久由 {@code LivingEntityArmorMixin} 按
 * {@code Damage.java:193-208} 接管。
 */
public final class MiteToolBlocking {
	private MiteToolBlocking() {
	}

	/** R196 {@code xj.d_():220-222}。 */
	public static final int USE_DURATION = 72000;

	/** MITE 工具（现代侧以 {@code MiteToolStats.of} 识别采掘/战斗工具，含剑/刀/匕首）。 */
	public static boolean isMiteTool(ItemStack stack) {
		return MiteToolStats.of(stack) != null;
	}

	/** R196 xj.canBlock defaults to true; the concrete tools below override it. */
	public static boolean canBlock(ItemStack stack) {
		MiteToolStats.Tool tool = MiteToolStats.of(stack);
		if (tool == null) return false;
		return switch (tool.type()) {
			case "hatchet", "mattock", "dagger", "knife", "cudgel", "hoe", "shears" -> false;
			default -> true;
		};
	}

	/** R196 uf.bv():202-204: the eligible tool must actually be in use. */
	public static boolean isBlocking(LivingEntity entity) {
		return entity.isUsingItem() && canBlock(entity.getUseItem());
	}
}
