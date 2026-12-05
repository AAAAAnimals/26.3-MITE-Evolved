package com.mite.mixin;

import com.mite.content.MiteDamageImmunity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 {@code sj:63-79}（末影水晶伤害免疫）的接入点。
 *
 * <pre>
 * sj:64-78  if (super.isImmuneTo(damage_source)) return true;
 *           if (damage_source.isMelee()) {
 *              ye item_stack = damage_source.getItemAttackedWith();
 *              if (item_stack != null &amp;&amp; item_stack.b().isTool()) {
 *                 xj item_tool = item_stack.getItemAsTool();
 *                 if (item_tool.isEffectiveAgainstBlock(aqz.blockMithril, 0)) return false;
 *              }
 *           }
 *           return true;
 * </pre>
 *
 * <p><b>26.3 适配</b>：{@code EndCrystal extends Entity}（**非** {@code LivingEntity}）⇒ 不能走
 * {@link MiteDamageImmunityMixin}（注入 {@code LivingEntity.isInvulnerableTo}）；改注入
 * {@code EndCrystal.hurtServer(ServerLevel,DamageSource,float)} 与
 * {@code EndCrystal.hurtClient(DamageSource)} 的 HEAD，免疫时置回 {@code false}（= 本次伤害无效）。
 * 两处目标均已 `javap` 自证存在于 {@code net.minecraft.world.entity.boss.enderdragon.EndCrystal}`（均为该类自身声明的 `final` 方法）。
 */
@Mixin(EndCrystal.class)
public class R196EnderCrystalImmunityMixin {
	@Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
	private void mite$r196EnderCrystalImmuneServer(ServerLevel level, DamageSource source, float amount,
			CallbackInfoReturnable<Boolean> cir) {
		if (MiteDamageImmunity.isEnderCrystalImmune(source)) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "hurtClient", at = @At("HEAD"), cancellable = true)
	private void mite$r196EnderCrystalImmuneClient(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
		if (MiteDamageImmunity.isEnderCrystalImmune(source)) {
			cir.setReturnValue(false);
		}
	}

	/** R196 sj:30-41 fire side effect, restricted to the authoritative server side. */
	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$r196CrystalFire(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		EndCrystal self = (EndCrystal) (Object) this;
		if (!(self.level() instanceof ServerLevel)) {
			return;
		}
		var pos = net.minecraft.core.BlockPos.containing(self.getX(), self.getY(), self.getZ());
		if (!self.level().getBlockState(pos).is(net.minecraft.world.level.block.Blocks.FIRE)) {
			self.level().setBlock(pos, net.minecraft.world.level.block.Blocks.FIRE.defaultBlockState(), 3);
		}
	}
}
