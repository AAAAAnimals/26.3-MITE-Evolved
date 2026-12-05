package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mite.content.ConversionScope;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.Villager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 僵尸感染村民成功时的世界事件（S1-016 条件/坐标；S1-017 顺序）。**仅本感染事件**。
 *
 * <p>canonical {@code tw.a(of):251-266}（感染成功分支）：
 * <pre>
 * tw var2 = new tw(this.q);                                          // 251 创建新僵尸
 * var2.j(target); this.q.e(target);                                  // 252-253 定位 / 移除原村民（abw.e → setDead）
 * var2.a((oi)null);                                                  // 254 finalizeSpawn
 * for (i=0..4) this.c(i,null);                                       // 256-258 清攻击者装备（S1-015）
 * var2.setVillager(true, ((ub)target).bT());                         // 260 职业
 * ...
 * this.q.d(var2);                                                    // 265 加入新僵尸（abw.d 返回 boolean，**被忽略**）
 * this.q.a((uf)null, 1016, (int)this.u, (int)this.v, (int)this.w, 0);// 266 事件（无 silent）
 * </pre>
 * 加入语义（{@code abw.java:1939-1964}）：{@code d(nn)} 在区块未加载/实体域外时返回 {@code false}，
 * 但 canonical {@code :265} **不检查**该返回 → 即使加入失败，事件（266）仍发送。原村民在 **265 之前**（253）已被移除。
 *
 * <p>现代（{@code Mob.convertTo:1224-1250}）：
 * <pre>
 * params.type().convert(this, newMob, params);
 * afterConversion.finalizeConversion(newMob);   // 1240 回调（原 S1-016 事件在此）
 * if (level instanceof ServerLevel) serverLevel.addFreshEntity(newMob);  // 1242 加入
 * if (params.type().shouldDiscardAfterConversion()) this.discard();      // 1246 移除原村民
 * </pre>
 * 即现代顺序为「回调(事件) → 加入 → discard」，与 canonical「移除村民(253) → 加入(265) → 事件(266)」不同。
 *
 * <p>事件语义/消费器（S1-016 已核）：canonical {@code 1016}↔现代 {@code 1026}({@code LevelEvent.SOUND_ZOMBIE_INFECTED})，
 * 同为僵尸感染音（2.0F、{@code (r-r)*0.2F+1.0F}、{@code +0.5}）。
 *
 * <p><b>S1-017 顺序修正</b>：抑制回调内事件，改在 {@code villager.convertTo(...)} 返回后（= 新实体已
 * {@code addFreshEntity}、原村民已 discard）发送一次，坐标用 canonical {@code (int)} 向零截断、无 silent 条件。
 * <b>不</b>以「加入成功返回」为条件（canonical {@code d()} 返回被忽略）。
 *
 * <p><b>撤回 S1-016 无依据表述</b>：S1-016 曾注「同 tick → 观测等价」——同 tick 不证明事件/实体包顺序或监听可观测性相同，已撤回。
 * F0646：本感染callback由R196InfectionCallback标记；R196InfectionOrderingMixin在初始化前移除源村民，
 * 并抑制convertTo尾部第二次discard。现顺序为定位/转换数据 → remove → 初始化/职业 → add → 事件；无加入成功门。
 */
@Mixin(Zombie.class)
public abstract class ZombieInfectionEventMixin {
	/**
	 * S1-017：抑制 {@code convertTo} 回调内的现代事件（原 S1-016 在此发送）。
	 * 事件改由 {@link #mite$postAddInfectionEvent} 在 {@code addFreshEntity} 之后发送一次，避免重复。
	 */
	@Redirect(
			method = "lambda$convertVillagerToZombieVillager$0(Lnet/minecraft/world/entity/npc/villager/Villager;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/monster/zombie/ZombieVillager;)V",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/server/level/ServerLevel;levelEvent(Lnet/minecraft/world/entity/Entity;ILnet/minecraft/core/BlockPos;I)V"
			)
	)
	private void mite$suppressInCallbackInfectionEvent(ServerLevel level, Entity source, int type, BlockPos pos, int data) {
		// 不在此发送（S1-017 移至 addFreshEntity 之后，仅一次）。
	}

	/**
	 * canonical {@code tw.a:265-266}：加入（{@code this.q.d(var2)}，返回值被忽略）之后发事件。
	 * 现代在 {@code villager.convertTo(...)} 内完成 {@code addFreshEntity}；本注入在该调用返回后发送一次。
	 *
	 * <p>条件：仅当转换确实产生新实体（{@code zombieVillager != null}，canonical 创建不会失败）；
	 * <b>不</b>以「加入成功返回」为条件。坐标 = canonical {@code (int)this.u/v/w}（向零截断，各轴独立），无 silent。
	 */
	@Inject(
			method = "convertVillagerToZombieVillager(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/npc/villager/Villager;)Z",
			at = @At("RETURN")
	)
	private void mite$postAddInfectionEvent(ServerLevel level, Villager villager, CallbackInfoReturnable<Boolean> cir, @Local(ordinal = 0) ZombieVillager zombieVillager) {
		if (zombieVillager != null) {
			Zombie self = (Zombie) (Object) this;
			level.levelEvent(null, 1026, new BlockPos((int) self.getX(), (int) self.getY(), (int) self.getZ()), 0);
		}
	}

	/**
	 * S1-038：在 {@code villager.convertTo(...)} 调用点周围设置/恢复转换请求 token（仅 {@code original.call} 一次），
	 * 使共享 {@code convertCommon} 的源效果/吸收继承抑制**只**命中本感染转换。返回值原样保留。
	 */
	@WrapOperation(
			method = "convertVillagerToZombieVillager(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/npc/villager/Villager;)Z",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/npc/villager/Villager;convertTo(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/entity/ConversionParams;Lnet/minecraft/world/entity/ConversionParams$AfterConversion;)Lnet/minecraft/world/entity/Mob;"
			)
	)
	private Mob mite$markInfectionConversion(Villager self, EntityType<?> type, ConversionParams params,
			ConversionParams.AfterConversion<?> after, Operation<Mob> original) {
		com.mite.content.R196InfectionCallback<Mob> orderedAfter = receiver -> {
			@SuppressWarnings("unchecked")
			ConversionParams.AfterConversion<Mob> callback = (ConversionParams.AfterConversion<Mob>) after;
			callback.finalizeConversion(receiver);
		};
		ConversionScope.Request prev = ConversionScope.markNextConversion(new ConversionScope.Request(self, type, params, orderedAfter));

		try {
			return original.call(self, type, params, orderedAfter);
		} finally {
			ConversionScope.restorePending(prev);
		}
	}
}
