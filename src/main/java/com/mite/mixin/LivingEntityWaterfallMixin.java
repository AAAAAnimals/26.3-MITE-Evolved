package com.mite.mixin;

import com.mite.content.MiteWaterfall;

import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.level.material.Fluid;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MITE R80.5：液体里按跳跃键的上浮系数（{@code of.java:2092-2130}）。
 *
 * <p>canonical 的五个门与五段计算：
 * <ol>
 *   <li>{@code of:2092} {@code if (this.bd)} —— 按着跳跃键（{@code of:2198-2200} 写入、
 *       {@code of:2073} 清零）且 {@code of:2093} {@code !(this instanceof EntityCubic) &&
 *       (this.H() || this.J())} —— 在水或在岩浆，且 {@code of:2094} {@code this.o == null}
 *       —— 不在骑乘；</li>
 *   <li>{@code of:2095-2100} 脚部材质 {@code outside_of_liquid} 与 {@code in_waterfall}
 *       （脚/头两处都 {@code id==9 && metadata==9}）；</li>
 *   <li>{@code of:2101} 基准系数：在液体且不在瀑布 {@code 1.0F}，否则 {@code 0.4375F}；</li>
 *   <li>{@code of:2102-2121} 玩家三修正（拉弓 ×0.4375、负面速度系数取 {@code 1+系数}、
 *       贴墙 {@code *0.7+0.3}）；</li>
 *   <li>{@code of:2123-2129} 夹到 {@code [0,1]} 后 {@code this.y += 0.04 * swim_modifier}。</li>
 * </ol>
 * 26.3 的同一时机是 {@code LivingEntity.jumpInLiquid(TagKey)}（调用点
 * {@code LivingEntity.java:3086-3107}：{@code jumping && isAffectedByFluids()} 且已下潜到
 * {@code getFluidJumpThreshold()} 之下）。R196 {@code of:2129} 把系数增量加到垂直速度
 * {@code this.y}；实体高度另存于 {@code this.v}（{@code nn.java:1786-1790,1825-1842}）。
 * 取消宿主固定 {@code +0.04} 后，按 R196 系数加到现有垂直速度，不直接移动实体坐标。
 *
 * <p>canonical {@code EntityCubic}（{@code th} 族：史莱姆/岩浆怪 + MITE 五方块怪）在 26.3
 * 对应 {@link AbstractCubeMob}，它们有自己的跳跃路径，故整段跳过（{@code of:2093}）。
 *
 * <p>客户端饥饿 {@code of:2104-2106}（{@code player.addHungerClientSide(0.01F)}）不参与位置计算；
 * 26.3 的饥饿条是服务端权威镜像，没有等价客户端预测面，登记为平台差异（见回执
 * {@code results-096.json} 的 knownDifferences）。
 */
@Mixin(LivingEntity.class)
public class LivingEntityWaterfallMixin {
	// of:2092-2130: any liquid depth uses swimming, even while standing on the bottom.
	@com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "aiStep", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/LivingEntity;getFluidJumpThreshold()D"))
	private double mite$noGroundJumpInShallowWater(double original) {
		LivingEntity self = (LivingEntity) (Object) this;
		return !(self instanceof AbstractCubeMob) && !self.isPassenger() && self.isInWater() ? 0.0 : original;
	}

	@com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "aiStep", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/LivingEntity;isInShallowFluid(Lnet/minecraft/tags/TagKey;)Z"))
	private boolean mite$noGroundJumpInShallowLava(boolean original) {
		LivingEntity self = (LivingEntity) (Object) this;
		return !(self instanceof AbstractCubeMob) && !self.isPassenger() && self.isInLava() ? false : original;
	}

	/**
	 * User-authorized shallow-water exit adjustment (2026-11-29).
	 * Keep the host's horizontal-collision gate, moved box and 0.3F impulse;
	 * only allow liquid overlap in this exit probe while the player is actively
	 * jumping. Without input, preserve vanilla's liquid gate to prevent water
	 * flow against a wall from triggering repeated automatic hops. R196 also
	 * rejects liquid here; this is a scoped gameplay adjustment, not parity.
	 */
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "jumpOutOfFluid", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/LivingEntity;isFree(DDD)Z"), require = 1, expect = 1, allow = 1)
	private boolean mite$allowLiquidOverlapForWallExit(LivingEntity self, double dx, double dy, double dz,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<Boolean> original) {
		if (!(self instanceof net.minecraft.world.entity.player.Player)
				|| !self.isJumping() || !self.isInWater() || self.isPassenger()) {
			return original.call(self, dx, dy, dz);
		}
		return self.level().noCollision(self, self.getBoundingBox().move(dx, dy, dz));
	}

	@Inject(method = "jumpInLiquid", at = @At("HEAD"), cancellable = true)
	private void mite$r196LiquidJumpModifier(TagKey<Fluid> type, CallbackInfo ci) {
		LivingEntity self = (LivingEntity) (Object) this;

		// of:2093 的 EntityCubic 排除与 of:2094 的骑乘门。
		if (self instanceof AbstractCubeMob || self.isPassenger()) {
			return;
		}

		float modifier = MiteWaterfall.r196LiquidJumpModifier(self);

		self.setDeltaMovement(self.getDeltaMovement().add(0.0, 0.04 * modifier, 0.0));
		ci.cancel();
	}
}
