package com.mite.mixin;

import com.mite.content.MiteStatusResistance;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 07 状态抗性-镇 · 接线裁决 **(a)**（统筹 2026-10-14 00:08）：**抑制**现代
 * {@code MOVEMENT_SPEED} 上由 {@code SLOWNESS}/{@code SPEED} 产生的**属性修饰符**（对玩家），
 * 使 R196 的单一乘性通道（{@code uf:686 aR *= getSpeedBoostOrSlowDownFactor()}）不与现代修饰符**双重计**；
 * 乘性施加见 {@link R196SpeedModifierMixin}。
 *
 * <p><b>2026-10-15 A 窗（L-9b-1）扩写</b>：同一 redirect 一并抑制现代 {@code STRENGTH}/{@code WEAKNESS} 在
 * {@code ATTACK_DAMAGE} 上的修饰符（对玩家）——现代为 {@code +3}/{-4} **ADD_VALUE**（{@code MobEffects:41-74}），
 * 与 R196 {@code tp.e} **op1** {@code ±0.4}/级（{@code ni:13/26}）通道/数值皆不同；R196 乘性项由
 * {@code MiteToolStats.applyR196MeleePotionFactor} 在 {@code Player.attack} 的 {@code ATTACK_DAMAGE} 读取处补施加。
 * **注意**：对同一指令**不得**再加第二个 {@code @Redirect}（Mixin 会冲突覆盖）⇒ 必须在此合并。
 *
 * <p>注入点：现代 {@code LivingEntity.onEffectAdded:1073-1076} 与 {@code onEffectUpdated:1089-1095} 的
 * {@code MobEffect.addAttributeModifiers(AttributeMap,int)}（后者先 {@code removeAttributeModifiers} 再 add）。
 * 仅对**玩家**且 effect 为 {@code SLOWNESS}/{@code SPEED}/{@code STRENGTH}/{@code WEAKNESS} 时跳过 add；
 * {@code onEffectRemoved} 的 {@code removeAttributeModifiers} 保持原样（按 id 移除未添加项为幂等 no-op）。
 *
 * <p><b>登记</b>：① R196 蛛网另有 {@code nn:928}（{@code this.K}）对运动量直接 ×0.25/×0.05/×0.25——与
 * {@link MiteStatusResistance#speedBoostVsSlowDown} 的 {@code this.K → −0.75} 是**两层**（R196 本即双管）；
 * 网接触状态与直接位移缩放统一由 {@link W07R196WebContactMixin} 处理；现代 COBWEB 的
 * {@code makeStuckInBlock} 通道已抑制，避免与 nn.K 分叉。其它方块碰撞副作用的全序仍待独立复核。
 * ② 力量/虚弱抑制**仅对玩家**（与速度同口径）；R196 亦施加于生物，**生物侧未接**（属 09/B 域，登记）。
 */
@Mixin(LivingEntity.class)
public class R196SpeedModifierSuppressionMixin {
	@Redirect(method = "onEffectAdded", require = 0, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/effect/MobEffect;addAttributeModifiers(Lnet/minecraft/world/entity/ai/attributes/AttributeMap;I)V"))
	private void mite$suppressOnAdded(MobEffect effect, AttributeMap attributeMap, int amplifier,
			MobEffectInstance instance, Entity source) {
		if (mite$shouldSuppress(effect)) {
			return;
		}

		if (!((Object) this instanceof net.minecraft.world.entity.player.Player)
				&& effect == net.minecraft.world.effect.MobEffects.SLOWNESS.value()) {
			var attribute = attributeMap.getInstance(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
			if (attribute != null) {
				var id = net.minecraft.resources.Identifier.withDefaultNamespace("effect.slowness");
				attribute.removeModifier(id);
				double amount = (double) -0.2F * (amplifier + 1);
				int freeAction = MiteStatusResistance.freeActionModifier((LivingEntity) (Object) this);
				if (freeAction > 0) amount *= 1.0F - freeAction * 0.8F / 4;
				attribute.addPermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
						id, amount, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			}
			return;
		}
		if (mite$mobMeleeEffect(effect, attributeMap, amplifier)) return;
		effect.addAttributeModifiers(attributeMap, amplifier);
	}

	@Redirect(method = "onEffectUpdated", require = 0, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/effect/MobEffect;addAttributeModifiers(Lnet/minecraft/world/entity/ai/attributes/AttributeMap;I)V"))
	private void mite$suppressOnUpdated(MobEffect effect, AttributeMap attributeMap, int amplifier,
			MobEffectInstance instance, boolean reapply, Entity source) {
		if (mite$shouldSuppress(effect)) {
			return;
		}

		if (!((Object) this instanceof net.minecraft.world.entity.player.Player)
				&& effect == net.minecraft.world.effect.MobEffects.SLOWNESS.value()) {
			var attribute = attributeMap.getInstance(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
			if (attribute != null) {
				var id = net.minecraft.resources.Identifier.withDefaultNamespace("effect.slowness");
				attribute.removeModifier(id);
				double amount = (double) -0.2F * (amplifier + 1);
				int freeAction = MiteStatusResistance.freeActionModifier((LivingEntity) (Object) this);
				if (freeAction > 0) amount *= 1.0F - freeAction * 0.8F / 4;
				attribute.addPermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
						id, amount, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			}
			return;
		}
		if (mite$mobMeleeEffect(effect, attributeMap, amplifier)) return;
		effect.addAttributeModifiers(attributeMap, amplifier);
	}

	@org.spongepowered.asm.mixin.Unique
	private boolean mite$shouldSuppress(MobEffect effect) {
		if (!((Object) this instanceof net.minecraft.world.entity.player.Player player)) {
			return false;
		}

		// 速度通道（R196 乘性通道见 MiteStatusResistance.speedBoostVsSlowDown）
		if (effect == net.minecraft.world.effect.MobEffects.SLOWNESS.value()
				|| effect == net.minecraft.world.effect.MobEffects.SPEED.value()) {
			return true;
		}

		// 攻击伤害通道（L-9b-1）：现代 STRENGTH(+3)/WEAKNESS(-4) ADD_VALUE
		// vs R196 tp.e op1 ±0.4/级（ni:13/26）⇒ 抑制其修饰符，乘性项见 MiteToolStats.applyR196MeleePotionFactor。
		return effect == net.minecraft.world.effect.MobEffects.STRENGTH.value()
				|| effect == net.minecraft.world.effect.MobEffects.WEAKNESS.value();
	}

	/**
	 * T3-05: R196 ni:13/26 strength/weakness apply to every living entity as tp.e op1 (base multiplier)
	 * +-0.4*(amplifier+1) (ni.a(int,ot):238-240). Players are handled via MiteToolStats; for mobs the host
	 * ADD_VALUE +3/-4 modifier is replaced by the R196 operation.
	 */
	@org.spongepowered.asm.mixin.Unique
	private boolean mite$mobMeleeEffect(MobEffect effect, AttributeMap attributeMap, int amplifier) {
		boolean strength = effect == net.minecraft.world.effect.MobEffects.STRENGTH.value();
		boolean weakness = effect == net.minecraft.world.effect.MobEffects.WEAKNESS.value();
		if (!strength && !weakness) return false;
		var attribute = attributeMap.getInstance(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
		if (attribute == null) return true;
		var id = net.minecraft.resources.Identifier.withDefaultNamespace(strength ? "effect.strength" : "effect.weakness");
		attribute.removeModifier(id);
		double amount = (strength ? 0.4 : -0.4) * (amplifier + 1);
		attribute.addPermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
				id, amount, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
		return true;
	}}
