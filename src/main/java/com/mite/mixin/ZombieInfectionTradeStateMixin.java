package com.mite.mixin;

import net.minecraft.world.entity.ai.gossip.GossipContainer;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.trading.MerchantOffers;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * R196 僵尸感染村民：**不继承源村民的交易/流言/交易经验**（S1-020，明确代码授权）。仅此感染回调。
 *
 * <p>canonical {@code tw.a(of):251-266} + {@code nn.j:2383-2385}：新 {@code tw} 仅 {@code var2.j(target)}
 * （= {@code b(x,y,z,yaw,pitch)}，只复制位置/朝向）与 {@code var2.setVillager(true, ((ub)target).bT())}
 * （{@code tw:74-86}，只设 {@code profession}，AI/数据标志）；**无源交易/流言/交易经验继承**。
 *
 * <p>现代 {@code Zombie.convertVillagerToZombieVillager} 的 {@code convertTo} 回调
 * （{@code lambda$convertVillagerToZombieVillager$0}）额外复制三项源数据：
 * {@code zombie.setGossips(villager.getGossips().copy())}、
 * {@code zombie.setTradeOffers(villager.getOffers().copy())}、
 * {@code zombie.setVillagerXp(villager.getVillagerXp())}。
 *
 * <p><b>禁止三项写回 + 绕开 {@code getOffers} 惰性源生成</b>（review S1-020 措辞修正）：{@code AbstractVillager.getOffers():113-124}
 * 在 {@code offers == null} 时会 {@code new MerchantOffers(); updateTrades(level)}
 * ——**惰性生成源村民交易并消耗随机**。故仅 no-op setter 不足：本类把 {@code Villager.getOffers()} 调用
 * 重定向为无害空容器（不读源、不触发生成），再 no-op 三个 setter。
 * 注意 {@code villager.getGossips()}/{@code GossipContainer.copy()} 与（重定向产生的）空 {@code offers.copy()}
 * **仍会求值**——已核**无源状态/随机副作用**（{@code GossipContainer.copy:170-173} 新建容器 putAll），属多余分配。
 *
 * <p><b>保留</b>：新对象自身默认值（{@code ZombieVillager} 字段 {@code gossips=null}、{@code tradeOffers=null}、
 * {@code villagerXp=0}，{@code ZombieVillager.java:77-79}）；{@code setVillagerData}/{@code setVillagerDataFinalized}
 * （职业/等级/类型映射不完整，不在本项）；S1-015 清理、S1-017 事件、S1-019 装备参数、lambda 其它初始化。<b>不改</b>全局 setter，
 * <b>不改</b>治愈路径（{@code ZombieVillager:247-255} 的消费逻辑不动；仅使新实体不再被赋源值）。
 */
@Mixin(Zombie.class)
public abstract class ZombieInfectionTradeStateMixin {
	private static final String INFECTION_CALLBACK =
			"lambda$convertVillagerToZombieVillager$0(Lnet/minecraft/world/entity/npc/villager/Villager;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/monster/zombie/ZombieVillager;)V";

	/**
	 * 抑制 {@code villager.getOffers()}：{@code AbstractVillager.getOffers} 会惰性生成交易（{@code updateTrades}，消耗随机/改源状态）。
	 * 返回无害空容器（随后 {@code setTradeOffers} 已被抑制，不会写入新实体）。
	 */
	@Redirect(
			method = INFECTION_CALLBACK,
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/npc/villager/Villager;getOffers()Lnet/minecraft/world/item/trading/MerchantOffers;"
			)
	)
	private MerchantOffers mite$noSourceOffersRead(Villager self) {
		return new MerchantOffers();
	}

	/** 抑制 {@code zombie.setTradeOffers(villager.getOffers().copy())} 的写回（保留新实体默认 {@code tradeOffers=null}）。 */
	@Redirect(
			method = INFECTION_CALLBACK,
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/monster/zombie/ZombieVillager;setTradeOffers(Lnet/minecraft/world/item/trading/MerchantOffers;)V"
			)
	)
	private void mite$noTradeOffersCopy(ZombieVillager self, MerchantOffers offers) {
		// 不写回（canonical 无源交易继承）
	}

	/** 抑制 {@code zombie.setGossips(villager.getGossips().copy())} 的写回（保留新实体默认 {@code gossips=null}）。 */
	@Redirect(
			method = INFECTION_CALLBACK,
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/monster/zombie/ZombieVillager;setGossips(Lnet/minecraft/world/entity/ai/gossip/GossipContainer;)V"
			)
	)
	private void mite$noGossipsCopy(ZombieVillager self, GossipContainer gossips) {
		// 不写回（canonical 无源流言继承）
	}

	/** 抑制 {@code zombie.setVillagerXp(villager.getVillagerXp())} 的写回（保留新实体默认 {@code villagerXp=0}）。 */
	@Redirect(
			method = INFECTION_CALLBACK,
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/monster/zombie/ZombieVillager;setVillagerXp(I)V"
			)
	)
	private void mite$noVillagerXpCopy(ZombieVillager self, int villagerXp) {
		// 不写回（canonical 无源交易经验继承）
	}
}
