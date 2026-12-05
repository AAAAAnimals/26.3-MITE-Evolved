package com.mite.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 死亡经验没有「击杀者装备附魔加成」这一层。
 *
 * <p>canonical 链路：{@code of.java:257-281} 的死亡掉落段先用
 * {@code of.getExperienceValue()}（{@code of.java:2521-2523} 基值 5，各物种覆写见
 * {@code EntityBoneLord:60} 等）算出经验总量，再在 {@code of:265-281} 里按
 * {@code oa.a} 分块成经验球；击杀者只通过 {@code aT > 0 或 isPlayer} 参与「是否掉落」的门，
 * 从不参与数值计算，全局也没有任何附魔读取。</p>
 *
 * <p>26.3 宿主把物种基值拆成 {@code getBaseExperienceReward}（护甲/装备骰、各物种覆写）后，
 * 在外层 {@code LivingEntity.getExperienceReward}（{@code LivingEntity.java:607-609}，
 * final）无条件跑一遍
 * {@code EnchantmentHelper.processMobExperience(level, killer, this, base)}
 * （{@code EnchantmentHelper.java:107-117}）：它遍历击杀者装备的
 * {@code modifyMobExperience} 附魔并对结果做加成。R196 无此附魔机制，
 * 一旦存在该类附魔（含数据包/其它模组添加），击杀经验就会被放大，与 canonical 不符。</p>
 *
 * <p>因此在本 mixin 里 HEAD 取消，直接把宿主自己算好的
 * {@code getBaseExperienceReward(level)} 返回：既保留
 * {@link W01MobExperienceMixin}（基值 5、屏蔽宿主每槽 {@code 1+nextInt(3)} 装备骰）、
 * {@link W01ZombieExperienceMixin}（幼年 2.5 改成 1.0）、
 * {@code R196WitchAndPigmanExperienceMixin}（女巫 20 / 僵尸猪灵 15 / 铁傀儡 20）
 * 与各物种 setXPReward 的全部结果，又不再让附魔二次放大。</p>
 *
 * <p>注册：类名 {@code W01MobExperienceRewardMixin}，{@code @Mixin} 目标
 * {@code net.minecraft.world.entity.LivingEntity}，需要由主窗写入
 * {@code mite-mod/src/main/resources/mite.mixins.json} 的 {@code mixins} 数组
 * （该文件为本窗口不可编辑的共享独占文件）。未注册时 Mixin 直接忽略本类，行为零变化。</p>
 */
@Mixin(LivingEntity.class)
public abstract class W01MobExperienceRewardMixin {
	@Shadow
	protected abstract int getBaseExperienceReward(ServerLevel level);

	@Inject(
			method = "getExperienceReward(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;)I",
			at = @At("HEAD"),
			cancellable = true)
	private void mite$r196NoMobExperienceEnchant(ServerLevel level, Entity killer,
			CallbackInfoReturnable<Integer> cir) {
		cir.setReturnValue(this.getBaseExperienceReward(level));
	}
}
