package com.mite.mixin;

import com.mite.content.MitePredation;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.squid.Squid;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 鱿鱼的两处缓慢施加（canonical `sc.java:270-284`）：
 *
 * <ul>
 *   <li>{@code b_(uf player)}（:271-275）：服务端、玩家距离 {@code < 1.0F}、且玩家不在船上 ⇒
 *       {@code player.c(new nj(ni.d.H, 200, 2))}（缓慢 200 tick / 等级 2）。</li>
 *   <li>{@code n(nn entity)}（:277-284）：服务端 + {@code preysUpon(entity)} + 活体 + {@code hasLineOfStrike}
 *       ⇒ 同一缓慢效果，然后再 {@code super.n(...)}。</li>
 * </ul>
 *
 * <p>现代 {@code Squid} 没有覆写 {@code Entity#playerTouch}/{@code LivingEntity#doPush}（SF-0058 的“touch 到空继承方法”），
 * 故在 {@code Entity} 侧拦截并只对鱿鱼生效。{@code hasLineOfStrike} 以 {@code hasLineOfSight} 等价（R196 该方法即射线可视判定）。
 */
@Mixin(LivingEntity.class)
public abstract class R196SquidSlownessMixin extends Entity {
	protected R196SquidSlownessMixin(net.minecraft.world.entity.EntityType<?> type, net.minecraft.world.level.Level level) {
		super(type, level);
	}
	private static final int SLOWNESS_TICKS = 200;
	private static final int SLOWNESS_AMPLIFIER = 2;

	@Override
	public void playerTouch(Player player) {
		super.playerTouch(player);
		if (!((Object) this instanceof Squid squid) || squid.level().isClientSide()) {
			return;
		}

		if (squid.distanceTo(player) < 1.0F && !(player.getVehicle() instanceof net.minecraft.world.entity.vehicle.boat.AbstractBoat)) {
			player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOWNESS_TICKS, SLOWNESS_AMPLIFIER), squid);
		}
	}

	@Inject(method = "doPush", at = @At("HEAD"))
	private void mite$squidContactSlowness(Entity pushed, CallbackInfo ci) {
		if (!((Object) this instanceof Squid squid) || squid.level().isClientSide()
				|| !(pushed instanceof LivingEntity living)) {
			return;
		}

		if (MitePredation.preysUpon(squid, living) && squid.hasLineOfSight(living)) {
			living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOWNESS_TICKS, SLOWNESS_AMPLIFIER), squid);
		}
	}
}