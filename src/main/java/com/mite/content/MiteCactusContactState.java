package com.mite.content;

import net.minecraft.world.entity.Entity;

/** Transient of/og cactus contact state; R196 does not persist these fields. */
public interface MiteCactusContactState {
	boolean mite$collidedWithEntities();
	long mite$lastCactusDamageTick();
	void mite$recordCactusDamage(long tick);

	/**
	 * canonical {@code of:2296 public boolean M() { return !this.M && this.aN() > 0.0F; }}
	 * — 即「未被移除且仍存活」。{@code of:2158-2169 bj()} 对
	 * {@code this.q.b(this, this.E.b(0.2F, 0.0, 0.2F))} 命中的每个实体用这个谓词过滤，
	 * 命中才 {@code this.n(var3)}（推挤）并置 {@code is_collided_with_entities = true}
	 * （{@code of:2165}）；{@code of:2148} 在服务器侧每 tick 先复位为 false。
	 *
	 * <p>注意它与 26.3 的 {@code Entity.isPushable()} 不等价：后者额外排除
	 * {@code isSpectator()} 与 {@code onClimbable()}（`LivingEntity:3366-3369`），而 R196 的
	 * {@code M()} 只要求存活；此外 1.6.4 没有旁观者概念（{@code isZevimrgvInTournament} 是另一件事）。
	 * 因此写入方应使用本谓词，而不是宿主 {@code isPushable()}。
	 */
	static boolean canBePushed(Entity entity) {
		return !entity.isRemoved() && entity.isAlive();
	}
}
