package com.mite.mixin;

import com.mite.content.MiteR196Projectile;
import com.mite.content.MiteRaycastPolicies;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 工单 #40：R196 投掷药水飞行 + 无方块分支（canonical {@code uu extends uq}）。
 *
 * <p><b>飞行</b>：策略 {@code setForBluntProjectile}（{@code uu:43}）+ 重力 {@code uu.e()=0.05F}。
 *
 * <p><b>方块分支</b>：R196 {@code uu.onImpact:60-107} **只有**喷溅段（无方块专属处理）⇒ 取消现代
 * {@code AbstractThrownPotion.onHitBlock}（其 water 药水灭火/蜡烛/营火为现代增益，R196 无）。**登记**：取消
 * 连带跳过 `super.onHitBlock` 的 `state.onProjectileHit`。
 */
@Mixin(AbstractThrownPotion.class)
public abstract class R196PotionFlightMixin implements MiteR196Projectile {
	@Override
	public MiteRaycastPolicies mite$r196ProjectilePolicies() {
		return MiteRaycastPolicies.FOR_BLUNT_PROJECTILE;
	}

	/** R196 {@code uu.e():28-31}：重力 0.05F。 */
	@Override
	public float mite$r196Gravity() {
		return 0.05F;
	}

	/** R196 {@code uu} 无方块分支（现代 water 灭火/蜡烛/营火为现代增益）⇒ 取消。 */
	@Inject(method = "onHitBlock", at = @At("HEAD"), cancellable = true)
	private void mite$r196NoPotionBlockEffect(BlockHitResult hitResult, CallbackInfo ci) {
		ci.cancel();
	}

	/**
	 * R196 {@code uu.onImpact:104} 只发 {@code levelEvent(2002, round(u), round(v), round(w), getPotionType())}——
	 * 现代 {@code AbstractThrownPotion.onHit:80-90} 对**瞬时效果**药水发 `2007`、并（非静音时）额外发 `1053` 音效
	 * ⇒ 本 mixin 把 `2007` 归一到 `2002`、并**抑制 `1053`**（R196 无该音效）。
	 *
	 * <p><b>target owner 必须是 {@code ServerLevel}（不是 {@code Level}）</b>：26.3 字节码里 {@code onHit} 的
	 * **4 处**调用（offset 117/136/155/174）常量池均为
	 * {@code #155 = Methodref #111.#156 // net/minecraft/server/level/ServerLevel.levelEvent:(ILnet/minecraft/core/BlockPos;I)V}
	 * （{@code levelEvent(I,BlockPos,I)} 声明在 {@code LevelAccessor}，接收者静态类型为 {@code ServerLevel}）。
	 * 2026-10-14 用 {@code tools\scan-mixin-injection-targets.ps1} 扫出：写 {@code Level} ⇒ **0 匹配** ⇒ 与
	 * `R196AbstractCubeMobMixin` 同类的建类期崩溃（潜在第三例）。
	 */
	@Redirect(method = "onHit", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerLevel;levelEvent(ILnet/minecraft/core/BlockPos;I)V"))
	private void mite$r196PotionLevelEvent(net.minecraft.server.level.ServerLevel level, int type, BlockPos pos, int data) {
		if (type == 1053) {
			return;
		}

		level.levelEvent(type == 2007 ? 2002 : type, pos, data);
	}
}
