package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mite.content.MiteToolStats;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * R196 用**原版物品 id** 保留的铁/金/木基础工具与剪刀，其合计攻击由 MITE 重算
 * （{@code xj.getCombinedDamageVsEntity:46-50} = {@code getBaseDamageVsEntity() + material.getDamageVsEntity()}；
 * 材质攻击 {@code akc.getDamageVsEntity:367-410}：铁 4、金 2、木 0 …）。
 *
 * <p>R196 {@code uf.calcRawMeleeDamageVs:1144} 的 {@code damage = this.a(tp.e).e()}
 * （= 玩家基础 1.0 + 手持物 ATTACK_DAMAGE modifier）；现代 {@code Player.attack} 同样读一次
 * {@code getAttributeValue(ATTACK_DAMAGE)}（该方法的字节码中该调用只出现一次），故在此替换**物品部分**。
 *
 * <p><b>L-9b-1（2026-10-15 A 窗）</b>：R196 力量/虚弱是 {@code tp.e} 上的 **op1**（{@code ±0.4}/级，{@code ni:13/26}），
 * 现代 {@code STRENGTH}/{@code WEAKNESS} 是 **ADD_VALUE**（{@code +3}/{-4}）。现代修饰符已由
 * {@code R196SpeedModifierSuppressionMixin} 抑制 ⇒ 本处按 R196 补乘性项
 * （{@code MiteToolStats.applyR196MeleePotionFactor}）。端口自有的 {@code mite:<material>_<type>} 工具其
 * ATTACK_DAMAGE 已在注册时按 R196 设定（{@code r196AttackDamage} 对它们返回 {@code original} 不变），
 * 但**力量/虚弱乘性项对两者一并施加**。
 */
@Mixin(Player.class)
public class R196VanillaToolDamageMixin {
	@ModifyExpressionValue(method = "attack",
			at = @At(value = "INVOKE",
					target = "getAttributeValue(Lnet/minecraft/core/Holder;)D"))
	private double mite$r196VanillaToolDamage(double original, Entity target) {
		Player self = (Player) (Object) this;
		return MiteToolStats.applyR196MeleePotionFactor(self,
				MiteToolStats.r196AttackDamage(self.getMainHandItem(), original));
	}
}
