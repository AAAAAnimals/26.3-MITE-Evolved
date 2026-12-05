package com.mite.mixin;

import com.mite.content.MitePotions;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-239 第 1 项：R196 {@code tv.a(of, float):264-299}（女巫投掷）替换现代 {@code Witch.performRangedAttack}。
 *
 * <p>药水**不建表**：{@code 32732/32698/32660/32696} 直接走 {@link MitePotions#createStack(int)}
 * （= canonical {@code zp.b(damage,false)} 的移植；实测解码 1 效果/条：7=瞬间伤害、2=缓慢、19=中毒、18=虚弱，
 * 见报告 §1 探针输出）。分支里的"防重复"检查用**解码出来的同一效果**：
 * {@code SLOWNESS}（{@code ni.d}）/ {@code POISON}（{@code ni.u}）/ {@code WEAKNESS}（{@code ni.t}）。
 *
 * <p>RNG：{@code nextFloat()} 只在"≤3 格且无虚弱"分支抽（canonical `:274`）；玩家 lead 的 {@code nextFloat()}
 * 只在 target 是玩家时抽（`:280`）。两者顺序不可换。
 *
 * <p>① R196 {@code tv.bT()} = 正在喝药 ⇒ 对应 {@code Witch.isDrinkingPotion()}，喝药期间不投掷；
 * ② {@code getPredictedPosX/Z(lead)} 走 {@code MiteLastReceivedMotion}（与恶魂瞄准同一实现）；
 * ③ {@code potion.B -= -20.0F}（俯仰角）在现代投掷里由 {@code shoot} 的方向决定 ⇒ 不单独设置。
 * **未游戏验证**。
 */
@Mixin(Witch.class)
public class R196WitchThrowMixin {
	@Inject(method = "performRangedAttack", at = @At("HEAD"), cancellable = true)
	private void mite$r196WitchThrow(LivingEntity target, float distanceFactor, CallbackInfo ci) {
		Witch self = (Witch) (Object) this;

		if (!(self.level() instanceof ServerLevel level)) {
			return;
		}

		// tv.a:266 `if (!this.bT())`：bT() = 正在喝药（DataWatcher 21），喝药期间不投掷。
		if (self.isDrinkingPotion()) {
			ci.cancel();
			return;
		}

		// tv.a:269/271：u + x、w + z（实体当前速度）；玩家分支稍后用 getPredictedPosX/Z 覆盖。
		double dx = target.getX() + target.getDeltaMovement().x - self.getX();
		double dy = target.getY() + target.getEyeHeight() - 1.1F - self.getY(); // tv.a:270 v + f()（f()=眼高）
		double dz = target.getZ() + target.getDeltaMovement().z - self.getZ();
		float horiz = Mth.sqrt((float) (dx * dx + dz * dz));

		int damage = 32732;

		if (horiz >= 8.0F && !target.hasEffect(MobEffects.SLOWNESS)) {
			damage = 32698;
		} else if (target.getHealth() >= 8.0F && !target.hasEffect(MobEffects.POISON)) {
			damage = 32660;
		} else if (horiz <= 3.0F && !target.hasEffect(MobEffects.WEAKNESS) && self.getRandom().nextFloat() < 0.25F) {
			damage = 32696;
		}

		double dSq = (float) (dx * dx + dz * dz);

		if (target instanceof Player player) {
			float lead = (float) Math.pow(dSq, 0.5) * (0.5F + self.getRandom().nextFloat());
			// tv.a:281-282 getPredictedPosX/Z(lead)：服务端玩家速度不模拟，用最后收到的移动包推算（tj 同一实现）。
			dx = com.mite.content.MiteLastReceivedMotion.predictedPosX(player, lead) - self.getX();
			dz = com.mite.content.MiteLastReceivedMotion.predictedPosZ(player, lead) - self.getZ();
		}

		ItemStack stack = MitePotions.createStack(damage);
		ThrownSplashPotion potion = new ThrownSplashPotion(level, self, stack);
		// tv first constructs uu(world,this): uq's owner constructor consumes one three-Gaussian launch
		// before tv overwrites its heading with a second launch. The host constructor only positions it.
		float yaw = self.getYRot() / 180.0F * (float)Math.PI;
		float pitch = self.getXRot() / 180.0F * (float)Math.PI;
		com.mite.content.MiteProjectileFlight.r196Launch(potion, new Vec3(
				-Mth.sin(yaw) * Mth.cos(pitch) * 0.4F,
				-Mth.sin((self.getXRot() - 20.0F) / 180.0F * (float)Math.PI) * 0.4F,
				Mth.cos(yaw) * Mth.cos(pitch) * 0.4F), 0.5F, 1.0F);
		potion.shoot(dx, dy + horiz * 0.2F, dz, 0.75F, 8.0F);

		Vec3 motion = potion.getDeltaMovement();
		double yCorrection = dSq * 0.001F - 0.025F;
		potion.setDeltaMovement(motion.x * (double)1.2F, (motion.y + yCorrection) * (double)1.2F, motion.z * (double)1.2F);

		level.addFreshEntity(potion);
		ci.cancel();
	}
}
