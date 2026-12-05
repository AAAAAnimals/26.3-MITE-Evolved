package com.mite.mixin;

import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * canonical {@code uf.attackTargetEntityWithCurrentItem}:
 * <ul>
 *   <li>{@code uf:1204-1207} 火焰附加在**伤害前**预点火 {@code target.d(1)}（= 1*20+10 = 30 tick），
 *       条件 {@code fire_aspect > 0 && !target.af()}（{@code af()} = 已在燃烧）；</li>
 *   <li>{@code uf:1278-1285} 主目标受创时 {@code target.d(fire_aspect * 4)}（= 80*level+10 tick），
 *       未受创且曾预点火则 {@code target.B()} 熄灭；</li>
 *   <li>{@code uf:1287-1289} 服务端无条件 {@code addHungerServerSide(0.3F * endurance)} —— 只受
 *       {@code uf:1189-1191 damage <= 0 return} 约束，与 {@code target_was_harmed} 无关。</li>
 * </ul>
 *
 * <p>火附魔预点火/命中结果及最后扣饥饿统一在 {@link PlayerAttackMixin}；
 * 本类只屏蔽现代额外的 0.1F 消耗，保留基线 Mixin 注册名。
 */
@Mixin(Player.class)
public class R196AttackHungerMixin {
	// Fire Aspect pre/post and canonical hunger now share PlayerAttackMixin's
	// result snapshot; no competing Redirect at hurtOrSimulate.

	@Redirect(method = "attack", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/player/Player;causeFoodExhaustion(F)V"))
	private void mite$noAdditionalModernAttackExhaustion(Player player, float amount) {
		// uf:1287-1289 is handled once by MiteActivityHunger.add, including endurance.
	}
}
