package com.mite.mixin;

import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.spider.CaveSpider;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 洞穴蜘蛛（{@code te}，{@code extends EntityArachnid}）命中效果：
 * {@code te.attackEntityAsMob:17-29} = {@code nj(ni.u.H, 480, 0)}（{@code ni.u} = {@code potion.poison}）
 * ——**固定 480 tick、无难度分支**。
 *
 * <p>现代 {@code CaveSpider.doHurtTarget} 按难度取 7/15 秒（普通/困难）、其它难度 0（不中毒）。
 * 此处：把难度读为 {@code HARD} 使现代门槛通过（R196 无难度门），并把毒时长改为 480。
 */
@Mixin(CaveSpider.class)
public class R196CaveSpiderPoisonMixin {
	/** te inherits og.a(oi); modern CaveSpider.finalizeSpawn is an empty override, not a super call. */
	@Inject(method = "finalizeSpawn", at = @At("HEAD"))
	private void mite$r196CaveSpiderSpawnBonus(
			net.minecraft.world.level.ServerLevelAccessor level,
			net.minecraft.world.DifficultyInstance difficulty,
			net.minecraft.world.entity.EntitySpawnReason reason,
			net.minecraft.world.entity.SpawnGroupData groupData,
			CallbackInfoReturnable<net.minecraft.world.entity.SpawnGroupData> cir) {
		com.mite.content.MiteSpawnBonus.applyR196((net.minecraft.world.entity.Mob) (Object) this);
	}

	/**
	 * R196 洞穴蜘蛛属性（{@code te.az():9-12}：{@code super} 12/28/1.0/4 + maxHealth 16、无护甲 → ARMOR 0）。
	 *
	 * <p><b>26.3 适配</b>：{@code createAttributes()} 为 {@code Spider} 的 **static** 方法（{@code CaveSpider} 仅继承）
	 * ⇒ 无法在 {@code CaveSpider} 上做 {@code @ModifyReturnValue}（且改 {@code Spider} 会波及普通蜘蛛）。
	 * 改为在**构造函数 TAIL** 按 R196 数值逐属性设 base value（实例级、仅洞穴蜘蛛）。
	 */
	@Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;)V",
			at = @At("TAIL"))
	private void mite$r196CaveSpiderAttributes(net.minecraft.world.entity.EntityType<?> type,
			net.minecraft.world.level.Level level, CallbackInfo ci) {
		net.minecraft.world.entity.monster.spider.CaveSpider self =
				(net.minecraft.world.entity.monster.spider.CaveSpider) (Object) this;
		var maxHealth = self.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);

		if (maxHealth != null) {
			maxHealth.setBaseValue(16.0);
		}

		var armor = self.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);

		if (armor != null) {
			armor.setBaseValue(0.0);
		}

		// canonical te.java:31-34：`getExperienceValue() { return super.getExperienceValue() * 2; }`
		// （基类 Monster = 5）⇒ 洞穴蜘蛛经验 10。MOB-AUDIT 2026-10-29（spider 链 P0-3）。
		((com.mite.mixin.MobXpRewardAccessor) self).mite$setXpReward(10);
	}

	@Redirect(method = "doHurtTarget", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/Level;getDifficulty()Lnet/minecraft/world/Difficulty;"))
	private Difficulty mite$r196NoDifficultyGate(Level level) {
		return Difficulty.HARD;
	}

	@Redirect(method = "doHurtTarget", at = @At(value = "NEW",
			target = "net/minecraft/world/effect/MobEffectInstance"))
	private MobEffectInstance mite$r196PoisonDuration(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect,
			int duration, int amplifier) {
		return new MobEffectInstance(MobEffects.POISON, 480, 0); // R196 te:17-29
	}
}
