package com.mite.mixin;

import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * A-257 关联差异（batch52 §4 新发现，batch54 落修）：减速每级幅度 −0.15 → −0.2。
 *
 * <pre>
 * R196 ni.java:10
 *   new ni(2, true, 5926017).b("potion.moveSlowdown").b(1, 0)
 *      .a(tp.d, "7107DE5E-7CE8-4030-940E-514C1F160890", -0.2F, 2);   // 每级 −0.2F，乘算
 * R196 of.java:2013-2027 getSpeedBoostVsSlowDown()
 *   slow_amount = slowdown_effect == null ? 0.0F : (slowdown_effect.c() + 1) * -0.2F;
 *
 * 26.3 MobEffects.java:22-27
 *   SLOWNESS = new MobEffect(HARMFUL, 9154528).addAttributeModifier(
 *      Attributes.MOVEMENT_SPEED, Identifier("effect.slowness"), -0.15F, ADD_MULTIPLIED_TOTAL);
 * 26.3 MobEffect.java:200-204 AttributeTemplate.create(amplifier)
 *   new AttributeModifier(id, amount * (amplifier + 1), operation);   // 与 R196 的 (amp+1)*amount 同构
 * </pre>
 *
 * <p>两者只在每级幅度上差 0.05：amplifier 5（Blob 接触、DemonSpider 毒牙等 R196 用法）时现代 −0.9、
 * R196 −1.2。此处把 SLOWNESS 的修饰符幅度改成 −0.2F，其余效果/属性/操作一律不碰。
 *
 * <p><b>未游戏验证</b>：需上机确认 ①Blob 命中后玩家移动速度倍率符合 R196 ②其它来源的减速同幅
 * ③客户端与服务端属性同步无异常（夜窗执行）。
 */
@Mixin(MobEffect.class)
public abstract class R196MobEffectPotencyMixin {

	private static final Identifier MITE$SLOWNESS_ID = Identifier.withDefaultNamespace("effect.slowness");

	@ModifyVariable(
		method = "addAttributeModifier",
		at = @At("HEAD"),
		argsOnly = true,
		ordinal = 0
	)
	private double mite$r196SlownessAmount(
		double amount,
		Holder<Attribute> attribute,
		Identifier id,
		double originalAmount,
		AttributeModifier.Operation operation
	) {
		if (attribute.is(Attributes.MOVEMENT_SPEED)
			&& operation == AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
			&& MITE$SLOWNESS_ID.equals(id)
			// Host MobEffects passes -0.15F, widened to double; -0.15 would never match.
			&& amount == (double) -0.15F) {
			// ni.java:10 passes -0.2F into ni.a(..., double, ...), preserving float rounding.
			return (double) -0.2F;
		}
		return amount;
	}
}
