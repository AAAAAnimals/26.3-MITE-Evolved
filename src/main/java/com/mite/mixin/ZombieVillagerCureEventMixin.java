package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.ConversionScope;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.Villager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 僵尸村民**治愈完成**时的世界事件「加入后发送」（S1-026，明确代码授权）。仅本治愈链。
 *
 * <p>canonical {@code tw.bW():338-351}：{@code ... this.q.e(this)(348 移除僵尸) → this.q.d(var1)(349 加入村民)
 * → var1.c(反胃200)(350) → this.q.a((uf)null,1017,(int)this.u,(int)this.v,(int)this.w,0)(351 事件)}；
 * {@code abw.d} 返回值被忽略。客户端消费者 {@code bfl:2556-2558} 播 {@code "mob.zombie.unfect"}（2.0F、
 * {@code (r-r)*0.2F+1.0F}、{@code +0.5}）。
 *
 * <p>现代 {@code ZombieVillager.finishConversion:231-271} 调 {@code this.convertTo(...)} 并**忽略返回**；
 * 事件在 {@code convertTo} 回调内、{@code addFreshEntity} **之前**。事件 {@code 1027} 消费者
 * {@code LevelEventHandler:163-167} 播 {@code ZOMBIE_VILLAGER_CONVERTED}（同音量/音调式；{@code playLocalSound(BlockPos)} 内部 {@code +0.5}）。
 *
 * <p><b>本 Mixin</b>：① 抑制回调内原事件（{@code levelEvent} 重定向为 no-op）；② 在 {@code finishConversion}
 * 自身的 {@code convertTo} 调用点局部 {@code @WrapOperation}，{@code original.call(...)} **恰好一次**，取得**返回实体**，
 * **非 null** 时（= 创建/转换正常完成）在**调用正常返回后**发一次 {@code levelEvent(null, 1027, 原僵尸 (int)xyz, 0)}，
 * **无 silent 门**。保持返回值；创建失败/已 removed 返回 null → **不发**；加入返回被忽略（沿用 canonical）。
 * <b>不</b>在 {@code finishConversion} RETURN 无条件播放；<b>不</b>新增全局 pending 字段/共享转换钩子；异常时**不**在 finally 强发。
 *
 * <p>字节码（javap 实证）：{@code finishConversion(ServerLevel)V} 内 {@code invokevirtual ZombieVillager.convertTo:
 * (Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/entity/ConversionParams;Lnet/minecraft/world/entity/ConversionParams$AfterConversion;)Lnet/minecraft/world/entity/Mob;}
 * （返回 {@code pop}）；回调 {@code lambda$finishConversion$0(ServerLevel,Villager)V} 内
 * {@code ServerLevel.levelEvent:(Lnet/minecraft/world/entity/Entity;ILnet/minecraft/core/BlockPos;I)V}。
 *
 * <p><b>S1-027</b>：canonical {@code tw.bW:350} {@code var1.c(new nj(ni.k.H, 200, 0))}（{@code ni.k}=id9 {@code potion.confusion}、
 * {@code ni.H}=效果 int id、{@code nj(id,duration,amplifier)}）≡ 现代 {@code MobEffectInstance(MobEffects.NAUSEA, 200, 0)}；
 * 现代在回调内（加入前）{@code villager.addEffect(NAUSEA,200,0)}。本 Mixin 抑制该原调用，并在 {@code convertTo} 包装
 * **非 null** 结果后、事件前对**返回村民**施加一次 {@code addEffect(new MobEffectInstance(MobEffects.NAUSEA, 200, 0))}。
 *
 * <p><b>未完成</b>：移除生命周期（canonical 移除→加入 vs 现代加入→discard）差异**明确未完成**；不称整个治愈同序。
 * 现代 {@code addEffect} 的监听/同步与原 {@code EntityLiving.c} 的差异未穷尽核验（登记，不盲修）。
 * 不改进度/职业装备/元数据传播/既有感染 Mixin；**唯一点声望处** = canonical {@code tw.bW:343 var1.bX()} → 新村民
 * {@code bz}（{@link com.mite.content.MiteVillageVillager#mite$onCuredIntoVillage()}，全村 +5 由村庄扫描消费）。
 */
@Mixin(ZombieVillager.class)
public abstract class ZombieVillagerCureEventMixin {
	/** A-348: tw:338-349 creates a new villager with nn.T initially zero.
	 * Mob.convertTo copies fallDistance before this callback and adds the villager after it.
	 * Reset at callback entry, before initialization/listeners and world insertion.
	 * The rest of the conversion lifecycle remains outside this local correction.
	 */
	@Inject(
			method = "lambda$finishConversion$0(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/npc/villager/Villager;)V",
			at = @At("HEAD"),
			require = 1)
	private void mite$r196ClearCuredFallDistance(ServerLevel level, Villager villager, CallbackInfo ci) {
		villager.fallDistance = 0.0D;
	}

	/** ① 抑制 {@code convertTo} 回调内的原事件（S1-026 移至 {@code convertTo} 返回后发送）。 */
	@Redirect(
			method = "lambda$finishConversion$0(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/npc/villager/Villager;)V",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/server/level/ServerLevel;levelEvent(Lnet/minecraft/world/entity/Entity;ILnet/minecraft/core/BlockPos;I)V"
			)
	)
	private void mite$suppressInCallbackCureEvent(ServerLevel level, Entity source, int type, BlockPos pos, int data) {
		// 不在此发送（S1-026 移至 convertTo 返回后，仅一次）。
	}

	/**
	 * ①b S1-027：抑制回调内原反胃施加（{@code villager.addEffect(NAUSEA,200,0)}）；仅此调用，不屏蔽其它效果。
	 * 原返回值为 {@code pop}（忽略），故返回 {@code false} 不改变调用点语义。
	 */
	@Redirect(
			method = "lambda$finishConversion$0(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/npc/villager/Villager;)V",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/npc/villager/Villager;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"
			)
	)
	private boolean mite$suppressInCallbackNausea(Villager self, MobEffectInstance effect) {
		return false; // 不在此施加（S1-027 移至 convertTo 返回后、事件前）。
	}

	/**
	 * ② 在 {@code finishConversion} 的 {@code convertTo} 调用点包裹：调用原方法恰好一次，取得返回实体，
	 * 非 null 时（S1-027）先对**返回村民**施加原反胃效果（200 tick / 0 级，一次），再发一次事件
	 * （原僵尸 {@code (int)} 坐标、无 silent）。返回原值。
	 */
	@WrapOperation(
			method = "finishConversion(Lnet/minecraft/server/level/ServerLevel;)V",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/monster/zombie/ZombieVillager;convertTo(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/entity/ConversionParams;Lnet/minecraft/world/entity/ConversionParams$AfterConversion;)Lnet/minecraft/world/entity/Mob;"
			)
	)
	private Mob mite$cureEventAfterConversion(ZombieVillager self, EntityType<?> type, ConversionParams params, ConversionParams.AfterConversion<?> after, Operation<Mob> original) {
		// S1-038：仅 original.call 周围设置/恢复转换请求 token；事件与反胃在作用域之外执行（避免后续监听消耗遗留请求）。
		ConversionScope.Request prev = ConversionScope.markNextConversion(new ConversionScope.Request(self, type, params, after));
		Mob result;

		try {
			result = original.call(self, type, params, after);
		} finally {
			ConversionScope.restorePending(prev);
		}

		if (result != null) {
			ZombieVillager zombie = (ZombieVillager) (Object) this;
			// canonical tw.bW:343 var1.bX()：治愈生成的新村民置 bz → 下次村庄扫描对该村庄全体声望 +5
			// （ub.bk:73-76 → rj.b(int):391-395）。R196 在移除僵尸(348)前调用，此处保持「先置位」。
			if (result instanceof com.mite.content.MiteVillageVillager cured) {
				cured.mite$onCuredIntoVillage();
			}
			// S1-027：canonical tw.bW:350 对返回新村民施加反胃 200/0（先效果后事件）。
			result.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 200, 0));
			// canonical tw.bW:351：原僵尸各轴 (int)（向零截断），无 silent 门。
			((ServerLevel) zombie.level()).levelEvent(null, 1027, new BlockPos((int) zombie.getX(), (int) zombie.getY(), (int) zombie.getZ()), 0);
		}

		return result;
	}
}
