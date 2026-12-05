package com.mite.content;

import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;

/**
 * R196 凝胶方块族**没有**现代 {@code MoveControl} 概念：其移动完全由 {@code EntityCubic.bl()}
 * 直接写 {@code be/bf/bd}（现代 {@code xxa/zza/jumping}）驱动（见 {@link com.mite.mixin.R196AbstractCubeMobMixin}）。
 *
 * <p>故以空实现替换 {@code AbstractCubeMob} 构造器装入的 {@code CubeMobMoveControl}
 * ——否则其在每 tick 会写 {@code zza/setSpeed} 覆盖 {@code bl()} 等价体的结果。
 */
public class MiteCubeMoveControl extends MoveControl<AbstractCubeMob> {
	public MiteCubeMoveControl(AbstractCubeMob mob) {
		super(mob);
	}

	@Override
	public void tick() {
		// R196 无 MoveControl；由 R196AbstractCubeMobMixin 的 bl() 等价体独占驱动。
	}
}
