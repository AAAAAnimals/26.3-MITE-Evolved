package com.mite.client;

import com.mite.content.MiteArrows;
import com.mite.content.MiteBows;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;

/**
 * R196 弓的「搭箭族 → 拉弓贴图族」与「拉弓阶段」客户端薄封装（F-0296 残差 ① / P-10）。
 *
 * <p>canonical 依据：
 * <ul>
 *   <li>族名：{@code ItemArrow.java:5-7} 的 10 个材质族名（与本类 {@link #FAMILIES} 逐字同序）、
 *       {@code wp.java:129-145} 的族索引取图（{@code bow_pull_icon_name_array[阶段 + 族索引*3]}）、
 *       {@code wp.java:190-196} 的「无搭箭时回落族 0（flint）」；</li>
 *   <li>阶段：{@code uf.java:1743-1766} 的图标三段（{@code fraction >= 0.9F} ⇒ 阶段 2、
 *       {@code >= 0.65F} ⇒ 阶段 1、{@code > 0.0F} ⇒ 阶段 0，{@code == 0.0F} 回落 super 的待机图标）、
 *       {@code wp.java:24-34} 的 {@code getTicksForMaxPull = 20 - 附魔折算}、
 *       {@code getTicksPulled = 已拉刻数}、{@code fraction = min(ticksPulled / ticksForMaxPull, 1)}
 *       （**未平滑**的原始比例；平滑曲线 {@code (f²+2f)/3} 只用于发射初速 {@code wp.a:48-49}）。</li>
 * </ul>
 *
 * <p>本类只写 <b>客户端渲染数据</b>，不参与任何玩法数值（速度见 {@link MiteBows#launchVelocityMultiplier}，
 * 伤害/掉落见 {@link MiteArrows}）：
 * <ul>
 *   <li>{@link DataComponents#CUSTOM_MODEL_DATA} 的 {@code strings[0]} = 箭族名，供
 *       {@code assets/mite/items/ancient_metal_bow.json} 与 {@code assets/mite/items/mithril_bow.json}
 *       里的 {@code select}（{@code custom_model_data}，index 0）选族；</li>
 *   <li>同一组件的 {@code floats[0]} = 阶段码（{@value #STAGE_DEFAULT} 默认档 ⇒ {@code *_arrow_0}、
 *       {@value #STAGE_HALF} 中档 ⇒ {@code *_arrow_1}、{@value #STAGE_FULL} 满档 ⇒ {@code *_arrow_2}），
 *       供上述两文件的 numeric {@code range_dispatch}（{@code custom_model_data}，index 0，阈值 0.5 / 1.5）分档。</li>
 * </ul>
 *
 * <p>阶段码 0 / 1 / 2 与 canonical 的阶段序号逐值同义；旧版用 {@code use_duration × 0.05} 的固定阈值
 * 0.65 / 0.9 表达同一三段，但那是**宿主刻数绝对值**，在 quickness 缩短满蓄力时会把阶段判错，故改由本类按
 * {@code wp.java:24-34} 折算后直接给出阶段码。
 *
 * <p>「选中箭」的权威判定在 {@link MiteBows#selectedArrowFamily(Player)}（W08 已落地：{@code wp.java:99-102}
 * 的取箭顺序；返回 {@code null} 表示无搭箭且非创造模式，其 javadoc 要求消费方回落族 0）。本类委托它，不再自算；
 * 只有非玩家射手才回落宿主 {@link LivingEntity#getProjectile(ItemStack)}，那只是兜底、不参与 R196 语义。
 */
public final class MiteBowModelData {
	/** {@code ItemArrow.java:5-7} 顺序（＝{@link MiteArrows#MATERIALS}，也是两个 items 定义的 10 个 {@code when}）。 */
	public static final String[] FAMILIES = {
			"flint", "obsidian", "copper", "silver", "rusted_iron", "gold", "iron", "mithril", "adamantium",
			"ancient_metal"
	};

	/** {@code wp.java:190-196}：无搭箭时报文回落族 0（flint），与两把弓 items 定义的 {@code select.fallback} 同值。 */
	public static final String DEFAULT_FAMILY = FAMILIES[0];

	/** {@code uf.java:1762-1766}：{@code 0 < fraction < 0.65} ⇒ 阶段 0（{@code *_arrow_0}）。 */
	public static final int STAGE_DEFAULT = 0;

	/** {@code uf.java:1760-1762}：{@code 0.65 <= fraction < 0.9} ⇒ 阶段 1（{@code *_arrow_1}）。 */
	public static final int STAGE_HALF = 1;

	/** {@code uf.java:1757-1760}：{@code fraction >= 0.9} ⇒ 阶段 2（{@code *_arrow_2}）。 */
	public static final int STAGE_FULL = 2;

	private MiteBowModelData() {
	}

	/** 箭栈 → 族名；非 MITE 箭或未知材质返回 {@link #DEFAULT_FAMILY}。 */
	public static String familyOfArrow(ItemStack arrowStack) {
		if (arrowStack == null || !MiteArrows.isMiteArrow(arrowStack)) {
			return DEFAULT_FAMILY;
		}

		return known(MiteArrows.materialName(arrowStack));
	}

	/**
	 * 本次拉弓的族名。玩家走 canonical 权威实现 {@link MiteBows#selectedArrowFamily(Player)}；它返回
	 * {@code null} 时按 {@code wp.java:190-196} 回落族 0（flint）。非玩家射手不可能是 R196 两把弓的合法使用者，
	 * 这里退到宿主弹射物只为不抛异常。
	 */
	public static String familyFor(LivingEntity shooter, ItemStack bowStack) {
		if (shooter == null || bowStack == null || bowStack.isEmpty()) {
			return DEFAULT_FAMILY;
		}

		if (shooter instanceof Player player) {
			String family = MiteBows.selectedArrowFamily(player);
			return family == null ? DEFAULT_FAMILY : known(family);
		}

		return familyOfArrow(shooter.getProjectile(bowStack));
	}

	/**
	 * 阶段码 0 / 1 / 2（{@code uf.java:1743-1766}）。{@code fraction} 用 canonical 的原始比例：
	 * {@code 已拉刻数 / 满蓄力刻数}，满蓄力刻数按 {@code wp.java:24-26}
	 * {@code 20 - aaw.getEnchantmentLevelFractionOfInteger(quickness, stack, 10)} 折算（端口的
	 * {@link MiteBows#ticksForMaxPull} 与发射和视野缩放共用）。
	 */
	public static int pullStage(LivingEntity shooter, ItemStack bowStack) {
		if (shooter == null || bowStack == null || bowStack.isEmpty()) {
			return STAGE_DEFAULT;
		}

		// wp.java:28-30：getTicksPulled = getMaxItemUseDuration() - item_in_use_count。
		int ticksPulled = bowStack.getUseDuration(shooter) - shooter.getUseItemRemainingTicks();

		if (ticksPulled <= 0) {
			return STAGE_DEFAULT;
		}

		int ticksForMaxPull = MiteBows.ticksForMaxPull(bowStack);
		float fraction = Math.min((float) ticksPulled / (float) ticksForMaxPull, 1.0F);

		if (fraction >= 0.9F) {
			return STAGE_FULL;
		}

		if (fraction >= 0.65F) {
			return STAGE_HALF;
		}

		return STAGE_DEFAULT;
	}

	/** 只对 R196 两把弓生效（{@code wp.java:4-6}）；其余物品不写组件。 */
	public static boolean isR196Bow(ItemStack stack) {
		return MiteBows.isBow(stack, MiteBows.MITHRIL_BOW) || MiteBows.isBow(stack, MiteBows.ANCIENT_METAL_BOW);
	}

	/**
	 * 把族名与阶段码写进弓栈的 {@code CUSTOM_MODEL_DATA}（{@code strings[0]} / {@code floats[0]}）。仅客户端执行
	 * （渲染用，不参与服务端状态）；两个值都未变化时不重写，避免每 tick 生成多余组件变更。
	 */
	public static void applyFamily(LivingEntity shooter, ItemStack bowStack) {
		if (shooter == null || bowStack == null || bowStack.isEmpty()) {
			return;
		}

		if (!shooter.level().isClientSide()) {
			return;
		}

		if (!isR196Bow(bowStack)) {
			return;
		}

		String family = familyFor(shooter, bowStack);
		int stage = pullStage(shooter, bowStack);
		CustomModelData current = bowStack.get(DataComponents.CUSTOM_MODEL_DATA);

		if (current != null && !current.strings().isEmpty() && family.equals(current.strings().get(0))
				&& Float.valueOf((float) stage).equals(current.getFloat(0))) {
			return;
		}

		bowStack.set(DataComponents.CUSTOM_MODEL_DATA,
				new CustomModelData(List.of((float) stage), List.of(), List.of(family), List.of()));
	}

	private static String known(String material) {
		for (String family : FAMILIES) {
			if (family.equals(material)) {
				return family;
			}
		}

		return DEFAULT_FAMILY;
	}
}
