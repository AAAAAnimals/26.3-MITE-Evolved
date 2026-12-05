package com.mite.content;

/**
 * R196 投掷物飞行（canonical {@code uq.EntityThrowable.l_():152-176}）的端口接入点——工单 #40。
 *
 * <p>由 {@code R196ThrowableFlightMixin}（挂现代 {@code ThrowableProjectile.tick}）驱动：
 * 命中判定由现代 {@code ProjectileUtil.clip + EntityHitResult} 改为 R196 单射线
 * （策略 + 方块命中截断 + 服务端实体最近 + {@code calcEntityBiasMethod2} 偏置），
 * 命中结果以 canonical {@code RaycastCollision} 交回 {@link #mite$onImpact}；
 * 运动次序（先位移后阻力/重力）与客户端视觉差异见 {@link MiteProjectileFlight} 类注释。
 */
public interface MiteR196Projectile {
	/** uh:241 snapshots speed before block impact rewrites its velocity. */
	default float mite$r196SpeedBeforeCollisionSq() { return 0.0F; }
	/**
	 * canonical {@code uq.l_():156-158} 的策略选择：蜘蛛网投掷物
	 * {@code setForThrownWeb}（= {@code for_selection_hit_liquids}）；其它钝投掷物
	 * {@code setForBluntProjectile}（{@code for_blunt_projectile}）。
	 */
	MiteRaycastPolicies mite$r196ProjectilePolicies();

	/**
	 * canonical {@code uq:170-175}：命中方块（非传送门）或实体时的 {@code onImpact(RaycastCollision)}。
	 *
	 * @return {@code true} = 本 tick 命中已由本类自行处理（{@code R196ThrowableFlightMixin} 不再交回现代命中路径）；
	 *         {@code false}（默认）= 交回现代 {@code hitTargetOrDeflectSelf}，以保留该投掷物既有的现代
	 *         {@code onHit*}/mixin 效果（如 {@code R196SnowballDamageMixin}）。
	 */
	default boolean mite$onImpact(MiteRaycastCollision collision) {
		return false;
	}

	/**
	 * canonical {@code uq.e():221} 的逐类重力（默认 {@code 0.03F}；经验瓶 {@code ut.e()=0.07F}）。
	 * 用于 {@code MiteProjectileFlight.applyInertiaAndGravity} 复刻 R196「位移后 {@code y-=e()}」。
	 */
	default float mite$r196Gravity() {
		return 0.03F;
	}

	/**
	 * canonical {@code uj.b/c/d}（火球族**存储**加速度向量 {@code dir.normalize()*0.1}；{@code uj:35-38/52-55}）。
	 * {@code null} = 非火球族/未由带方向构造器生成（调用方回退现代「沿当前动量」表达）。
	 */
	default net.minecraft.world.phys.Vec3 mite$r196Acceleration() {
		return null;
	}

	/**
	 * canonical {@code uj.attackEntityFrom:241-263} 打击回弹：被生物击打（未毁）时把**速度**设为攻击者视线
	 * {@code responsible.aa()}、**加速度**设为该视线 {@code ×0.1}、并把所有者改为攻击者。
	 */
	default void mite$setR196Acceleration(net.minecraft.world.phys.Vec3 velocity) {
	}

	/**
	 * canonical {@code uh:12}（{@code last_entity_harmed}）：本投掷物上次**造成负效果**的实体。
	 * 默认 {@code null}（非箭族不涉及；箭由 {@code R196ArrowFlightMixin} 覆写）。
	 */
	default net.minecraft.world.entity.Entity mite$r196LastEntityHarmed() {
		return null;
	}

	/** canonical {@code uh:417-418}：置位（仅「造成负效果」时）。默认 {@code no-op}。 */
	default void mite$setR196LastEntityHarmed(net.minecraft.world.entity.Entity entity) {
	}
}
