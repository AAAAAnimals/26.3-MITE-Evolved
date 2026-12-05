package com.mite.mixin;

import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * R196 村民感染僵尸村民：**不继承源 {@code VillagerDataFinalized}**（S1-035，明确代码授权）。仅此感染回调。
 *
 * <p>canonical {@code tw:251-266}（村民→僵尸村民）：{@code new tw(this.q)} → {@code var2.j(target)} 位置 →
 * {@code this.q.e(target)} 移除 → {@code var2.a((oi)null)} 初始化 → 清攻击者 5 槽（S1-015）→
 * {@code var2.setVillager(true, ((ub)target).bT())}（**只取源职业**，S1-022）→ {@code this.q.d(var2)} → 音效 1016。
 * canonical **无 {@code Finalized} 概念**，故无该源继承。
 *
 * <p>现代 {@code Zombie.convertVillagerToZombieVillager:233-252} 的回调
 * {@code lambda$convertVillagerToZombieVillager$0(Villager,ServerLevel,ZombieVillager)V}
 * （javap 实证，接收者 = {@code aload_3} 新僵尸村民）在 {@code finalizeSpawn} **之前**复制源标记：
 * {@code 0: aload_3; 1: aload_1; 2: Villager.getVillagerDataFinalized:()Z;
 * 5: ZombieVillager.setVillagerDataFinalized:(Z)V}（**恰一次**）。
 * 该标记影响随后的 {@code VillagerDataHolder.finalizeVillagerType:15-20} 是否执行（{@code false} → 按群系设 type 并置 true；{@code true} → 跳过）。
 *
 * <p><b>本类</b>仅把该调用 {@code @Redirect} 为 **no-op**：**不硬写 false**、不复制源值；
 * <b>保留接收者自身</b> Finalized 值，随后 {@code ZombieVillager.finalizeSpawn:132-138} → {@code finalizeVillagerType}
 * 按**自身**值走原分支；之后 S1-022 只复制源职业并保留该点 type/level。
 *
 * <p><b>不改</b>：接口内部初始化（{@code finalizeVillagerType} 内 {@code setVillagerDataFinalized(true)} 不在本回调）、
 * 全局 setter、NBT、装备/交易/工具门/事件、治愈方向、原初始化 RNG、源村民。
 * <b>保持</b> S1-022（只复制职业）、S1-024 raw int（{@code ZombieInfectionProfessionIdMixin}，独立字段）、
 * S1-015/S1-019/S1-020 及其它感染 Mixin。**不把 Holder 当完整职业映射**。
 *
 * <p><b>S1-019 分层</b>：装备参数 {@code keepEquipment} 的**基础源码**为 {@code true}（{@code Zombie:236}），
 * **项目有效值**为 {@code false}（S1-019 局部改 index=1）——本项**不重复修改**装备参数。
 *
 * <p><b>边界</b>：源 Finalized 真/假**均不继承**；接收者自身分支保留；跨群系源 type 不因该源标记锁定；
 * 源/接收者类型分清；转换 {@code null} 无回调；异常按实际位置传播（无 catch/finally/回滚）。
 */
@Mixin(Zombie.class)
public abstract class ZombieInfectionFinalizedSuppressionMixin {
	private static final String INFECTION_CALLBACK =
			"lambda$convertVillagerToZombieVillager$0(Lnet/minecraft/world/entity/npc/villager/Villager;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/monster/zombie/ZombieVillager;)V";

	/**
	 * 感染回调内 {@code ZombieVillager.setVillagerDataFinalized(Z)}（instr 5）：no-op（不写 false、不复制源值）。
	 */
	@Redirect(
			method = INFECTION_CALLBACK,
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/monster/zombie/ZombieVillager;setVillagerDataFinalized(Z)V"
			)
	)
	private void mite$noSourceFinalized(ZombieVillager receiver, boolean sourceFinalized) {
		// 不写回（保留接收者自身 Finalized；canonical 无 Finalized 源继承）
	}
}
