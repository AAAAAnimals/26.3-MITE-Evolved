package com.mite.mixin;

import net.minecraft.world.entity.ai.control.MoveControl;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * NF-004：R196 导航器把体朝向按 30 度限幅写回，现代 {@code MoveControl} 是 90 度。
 *
 * <pre>
 * pf.java:44-46   if (var8 &gt;= 2.5000003E-7F) {
 *                     float var10 = (float)(Math.atan2(var4, var2) * 180.0 / Math.PI) - 90.0F;
 *                     this.a.A = this.a(this.a.A, var10, 30.0F);      // 每 tick 最多转 30 度
 *                 }
 * MoveControl.java:95-96                  float yRotD = (float)(Mth.atan2(zd, xd) * 180.0F / (float)Math.PI) - 90.0F;
 *                                         this.mob.setYRot(this.rotlerp(this.mob.getYRot(), yRotD, 90.0F));
 * </pre>
 *
 * <p>两个写点同构：都是从 {@code (dz, dx)} 的 atan2 得到目标偏航、再按「每 tick 最大转角」把
 * <em>身体</em>朝向（{@code yRot} / R196 的 {@code A}）夹过去，都在寻路推进分支内（现代仅
 * {@code Operation.MOVE_TO}，R196 仅 {@code var8 &gt;= 2.5E-7} 即目标点未达）。差别只有限幅常量。
 *
 * <p><b>为什么用 {@code ordinal = 1}</b>：{@code tick()} 里有两个 {@code 90.0F} —— 第一次出现在
 * {@code MoveControl.java:95} 的 {@code atan2(...) - 90.0F}（偏航基准，<em>不能</em>改），第二次才是
 * {@code :96} 传给 {@code rotlerp} 的限幅。字节码中常量按求值顺序出现，故第二个才是限幅，写死
 * {@code ordinal = 1} 以免误伤 {@code :95}。{@code rotlerp} 本体（{@code :132}）与 {@code STRAFE}
 * 分支（{@code :58-83}，用的是 {@code setZza/setXxa} 而非偏航）都不改。
 *
 * <p><b>影响面（全局手感）</b>：凡走 {@link net.minecraft.world.entity.ai.navigation.PathNavigation}
 * 的生物都经此限幅，因此 {@code MiteMovementGoal} 全族（{@code MiteGetOutOfWaterGoal}、
 * {@code MiteAvoidFireGoal}、{@code MiteMoveToItemGoal}/{@code MiteMoveToRepairItemGoal}、
 * {@code MiteSeekShelterFromRainGoal}）、{@code MiteR196WanderGoal} 以及原版
 * {@code WaterAvoidingRandomStrollGoal}、{@code MeleeAttackGoal}、{@code FollowOwnerGoal}、
 * {@code BreedGoal} 等全部受影响；只写 {@code LookControl} 的 goal（{@code LookAtPlayerGoal}、
 * {@code RandomLookAroundGoal}）与 {@code FloatGoal} 不受影响。
 *
 * <p><b>受影响生物（仓库内已核实的 goal 装配点）</b>：
 * <ol>
 *   <li>{@code MiteMeleeAttackGoal} / 原版 {@code MeleeAttackGoal} 使用者：{@code MiteEarthElemental}、{@code MiteFireElemental}、{@code MiteGhoul}、{@code MiteHellhound}、{@code MiteInvisibleStalker}、{@code MiteWight}；</li>
 *   <li>{@code MiteR196WanderGoal} / {@code WaterAvoidingRandomStrollGoal} 使用者：上述六者 + {@code MiteShadow}；</li>
 *   <li>{@code MiteR196RangedAttackGoal}（F-0824 新建，内部 {@code navigation.moveTo} ⇒ MOVE_TO）：雪傀儡，以及后续接入该 goal 的远程生物；</li>
 *   <li>{@code MiteCubeMoveControl extends MoveControl<AbstractCubeMob>}（{@code R196AbstractCubeMobMixin.java:267} 安装）：明胶立方全族走同一 {@code tick()} 的 MOVE_TO 分支；</li>
 *   <li>原版 AI 直接使用者：僵尸/骷髅/苦力怕/蜘蛛/末影人（{@code MeleeAttackGoal}/{@code WaterAvoidingRandomStrollGoal}/{@code SwellGoal} 驱动的寻路）、村民与家畜（{@code MoveThroughVillageGoal}/{@code RandomStrollGoal}/{@code BreedGoal}/{@code FollowParentGoal}/{@code PanicGoal}）；</li>
 *   <li>不受影响：{@code FloatGoal}、{@code LookAtPlayerGoal}、{@code RandomLookAroundGoal}、{@code LookControl} 全族，以及不经 {@code MoveControl} 的自定义位移（弹射物、{@code MiteShadow} 瞬移）。</li>
 * </ol>
 * 观感：R196 的 30°/tick 在 20 tps 下等价 600°/s，实机表现为「拐急弯贴弧线、转身有可见延迟」；现代 90° 近似瞬时转向 ⇒ 本项会让上述生物在拐角处明显「更钝」，属全局手感变化而非单族修复。
 *
 * <p><b>未游戏验证</b>（compile = NOT_RUN / runtime = NOT_TESTED）。
 */
@Mixin(MoveControl.class)
public class R196MoveControlTurnRateMixin {
	@org.spongepowered.asm.mixin.Shadow @org.spongepowered.asm.mixin.Final protected net.minecraft.world.entity.Mob mob;
	@org.spongepowered.asm.mixin.Shadow protected double wantedX;
	@org.spongepowered.asm.mixin.Shadow protected double wantedY;
	@org.spongepowered.asm.mixin.Shadow protected double wantedZ;
	@org.spongepowered.asm.mixin.Shadow protected double speedModifier;
	@org.spongepowered.asm.mixin.Shadow protected float rotlerp(float current, float target, float limit) { throw new AssertionError(); }

	/** pf.c/getStepHeightSimply: horse/golem test chain uses actual translated collision tops. */
	@org.spongepowered.asm.mixin.injection.Inject(method = "tick", at = @org.spongepowered.asm.mixin.injection.At(
			value = "FIELD", target = "Lnet/minecraft/world/entity/ai/control/MoveControl;operation:Lnet/minecraft/world/entity/ai/control/MoveControl$Operation;",
			opcode = 181, ordinal = 1, shift = org.spongepowered.asm.mixin.injection.At.Shift.AFTER), cancellable = true)
	private void mite$canonicalStepJump(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		if (!(mob instanceof net.minecraft.world.entity.animal.equine.AbstractHorse)
				&& !(mob instanceof net.minecraft.world.entity.animal.golem.IronGolem)) return;
		mob.setZza(0);
		double dx = wantedX - mob.getX(), dz = wantedZ - mob.getZ();
		double dy = wantedY - net.minecraft.util.Mth.floor(mob.getBoundingBox().minY + 0.5);
		if (dx * dx + dy * dy + dz * dz >= 2.5000003E-7F) {
			float target = (float)(Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
			mob.setYRot(rotlerp(mob.getYRot(), target, 30.0F));
			mob.setSpeed((float)(speedModifier * mob.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)));
			if (mob.onGround()) {
				var bb = mob.getBoundingBox();
				var shifted = new net.minecraft.world.phys.AABB(bb.minX, bb.minY - 2, bb.minZ, bb.maxX, bb.maxY + 1, bb.maxZ).move(dx, 0, dz);
				double top = net.minecraft.util.Mth.floor(wantedY) - 2;
				for (var shape : mob.level().getBlockCollisions(mob, shifted)) if (!shape.isEmpty()) top = Math.max(top, shape.max(net.minecraft.core.Direction.Axis.Y));
				double height = top - bb.minY;
				if (mob.level().getBlockState(mob.blockPosition()).is(net.minecraft.world.level.block.Blocks.CAULDRON)
						|| height > mob.maxUpStep() && height <= 1.25 && dx * dx + dz * dz < 1.0) mob.getJumpControl().jump();
			}
		}
		ci.cancel();
	}

	/** pf.java:46 的 30.0F；MoveControl.java:96 的 90.0F（ordinal 1）。 */
	@ModifyConstant(method = "tick", constant = @Constant(floatValue = 90.0F, ordinal = 1))
	private float mite$r196TurnRateLimit(float modernLimit) {
		return 30.0F;
	}
}
