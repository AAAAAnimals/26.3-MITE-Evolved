package com.mite.mixin;

import com.mite.content.MiteDamageImmunity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 生物伤害免疫接入（{@code of.isImmuneTo}）——见 {@link MiteDamageImmunity}。
 *
 * <p>影子/夜翼：仅对魔法/阳光有效；尸鬼（wight）：仅火/熔岩/魔法有效。
 *
 * <p><b>26.3 适配（启动修复）</b>：{@code isInvulnerableTo} 在 26.3 已移到
 * {@code LivingEntity.isInvulnerableTo(ServerLevel, DamageSource)}（旧 {@code Entity.isInvulnerableTo(DamageSource)}
 * 不复存在；{@code Entity} 侧只有 {@code isInvulnerableToBase(DamageSource)}）→ 注入目标与回调签名同步更新。
 *
 * <p><b>Ghast 火球反弹</b>：canonical {@code tj:22-25}（{@code EntityGhast.attackEntityFrom}）在进入通用伤害管线
 * **之前**把「玩家反弹的火球」伤害改成 1000 且 {@code setIgnoreSpecificImmunities()}；{@code tj:32-34} 是同一条件下
 * 的击杀成就（由 {@code MiteKillAchievementMixin} / {@code MiteAchievementGrant.onKill} 承担）。此处在
 * {@code hurtServer} 的入参上按同一条件改写（源标记 {@code ignoreSpecific}、金额覆盖为 1000.0F），与
 * {@code nn:1694} 的 {@code !damage.ignoreSpecificImmunities()} 门对应。
 */
@Mixin(LivingEntity.class)
public class MiteDamageImmunityMixin {
	@Inject(method = "isInvulnerableTo", at = @At("HEAD"), cancellable = true)
	private void mite$r196DamageImmunity(ServerLevel level, DamageSource source, CallbackInfoReturnable<Boolean> cir) {
		LivingEntity self = (LivingEntity) (Object) this;

		if (MiteDamageImmunity.isImmune(self, source)) {
			cir.setReturnValue(true);
		}
	}

	/** canonical {@code tj:23-24}：{@code damage.isFireballFromPlayer()} ⇒ {@code setIgnoreSpecificImmunities()}。 */
	@ModifyVariable(method = "hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z",
			at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 1)
	private DamageSource mite$r196GhastFireballSource(DamageSource source) {
		if (!((Object) this instanceof Ghast) || MiteDamageImmunity.ignoresSpecificImmunities(source)) {
			return source;
		}

		if (!mite$isPlayerReflectedFireball(source)) {
			return source;
		}

		return MiteDamageImmunity.ignoringSpecificImmunities(source);
	}

	/** canonical {@code tj:24}：{@code damage.setAmount(1000.0F)}（无条件覆盖，先于通用管线）。 */
	@ModifyVariable(method = "hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z",
			at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 1)
	private float mite$r196GhastFireballAmount(float damage, ServerLevel level, DamageSource source) {
		if (!((Object) this instanceof Ghast)) {
			return damage;
		}

		return mite$isPlayerReflectedFireball(source) ? 1000.0F : damage;
	}

	/** canonical {@code Damage.isFireballFromPlayer()}（{@code MiteAchievementGrant:241}：{@code "fireball".equals(n()) && wasCausedByPlayer()}）。 */
	private static boolean mite$isPlayerReflectedFireball(DamageSource source) {
		return "fireball".equals(source.getMsgId()) && source.getEntity() instanceof Player;
	}
}
