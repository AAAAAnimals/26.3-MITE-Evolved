package com.mite.mixin;

import net.minecraft.world.entity.ai.gossip.GossipContainer;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.trading.MerchantOffers;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * R196 僵尸村民治愈：**不继承源僵尸村民的交易/流言/交易经验**（S1-032，明确代码授权）。仅此治愈回调。
 *
 * <p>canonical {@code tw.bW():338-351}：全新 {@code new ub(this.q)}（{@code ub(abw):22} → {@code ub(abw,0)} 职业 0）
 * → {@code var1.j(this)}（位置）→ {@code var1.a((oi)null)}（{@code finalizeSpawn}）→ {@code var1.p(this.profession)}
 * （**仅恢复职业**）→ {@code var1.bX()}（{@code ub:510-512} 置 {@code bz=true}）→ 移除僵尸、加入新村民、反胃、音效 1017。
 * **无 gossips / tradeOffers / villagerXp 源继承**。
 *
 * <p>现代 {@code ZombieVillager.finishConversion} 的 {@code convertTo} 回调（{@code lambda$finishConversion$0}）在
 * {@code setVillagerDataFinalized}/{@code setVillagerData} 之后额外复制三项源数据（javap 实证，各**恰一次**）：
 * {@code 101: Villager.setGossips:(Lnet/minecraft/world/entity/ai/gossip/GossipContainer;)V}（源 {@code this.gossips}）、
 * {@code 119: Villager.setOffers:(Lnet/minecraft/world/item/trading/MerchantOffers;)V}（源 {@code this.tradeOffers.copy()}）、
 * {@code 127: Villager.setVillagerXp:(I)V}（源 {@code this.villagerXp}）。
 *
 * <p><b>本类</b>仅把该回调内这三处 setter {@code @Redirect} 为 **no-op**：不调用原方法、**不写空/零**（不调
 * {@code setGossips(new GossipContainer())} 或 {@code setVillagerXp(0)}）、**不清源存储**、不改 NBT 读取、不改其它 setter。
 *
 * <p><b>参数求值</b>：三处实参**仍会求值**——已核**无源状态改变、无随机**：源字段 {@code this.gossips}/{@code this.tradeOffers}
 * 为**直接字段读取**（javap {@code 90: getfield #170} / {@code 105: getfield #160}），**无** {@code AbstractVillager.getOffers():113-124}
 * 那种惰性生成，故**不**照搬感染任务 S1-020 的 {@code getOffers} 拦截；{@code MerchantOffers.copy():...}
 * （{@code new MerchantOffers(size)} + 逐个 {@code offer.copy()} = {@code new MerchantOffer(this)}）为纯数据复制，
 * 无 RNG、无源改变，属多余分配。
 *
 * <p><b>保留</b>：新村民自身默认值（{@code Villager.java:120} {@code gossips = new GossipContainer()}（空）、
 * {@code AbstractVillager.java:59} {@code offers = null}（惰性）、{@code Villager.java:123} {@code villagerXp = 0}）；
 * 职业 Holder 及原 int 元数据、{@code setVillagerData}/{@code setVillagerDataFinalized}、{@code finalizeSpawn}、
 * {@code refreshBrain}、进度、装备抑制、S1-031 声望事件抑制、反胃 200/0→音效。
 *
 * <p><b>边界</b>：源三项空/非空/非零/读档恢复均不写到新实体；新实体自身值不清除；创建 {@code null} 不进入回调；
 * 异常按发生位置传播（无新 catch/finally/回滚）；其它交易/声望/感染方向不变。**不宣称**新村民一定没有自身交易或 gossip
 * （{@code finalizeSpawn} 等仍可能产生自身数据）。
 */
@Mixin(ZombieVillager.class)
public abstract class ZombieVillagerCureTradeStateMixin {
	private static final String CURE_CALLBACK =
			"lambda$finishConversion$0(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/npc/villager/Villager;)V";

	/** 抑制 {@code villager.setGossips(this.gossips)} 的写回（保留新村民自身 gossips；{@code setGossips} 实为 {@code putAll} 合并，非替换）。 */
	@Redirect(
			method = CURE_CALLBACK,
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/npc/villager/Villager;setGossips(Lnet/minecraft/world/entity/ai/gossip/GossipContainer;)V"
			)
	)
	private void mite$noGossipsInherit(Villager self, GossipContainer gossips) {
		// 不写回（canonical 无源流言继承）
	}

	/** 抑制 {@code villager.setOffers(this.tradeOffers.copy())} 的写回（保留新村民自身 {@code offers}，默认 null）。 */
	@Redirect(
			method = CURE_CALLBACK,
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/npc/villager/Villager;setOffers(Lnet/minecraft/world/item/trading/MerchantOffers;)V"
			)
	)
	private void mite$noOffersInherit(Villager self, MerchantOffers offers) {
		// 不写回（canonical 无源交易继承）
	}

	/** 抑制 {@code villager.setVillagerXp(this.villagerXp)} 的写回（保留新村民自身 {@code villagerXp}，默认 0）。 */
	@Redirect(
			method = CURE_CALLBACK,
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/npc/villager/Villager;setVillagerXp(I)V"
			)
	)
	private void mite$noVillagerXpInherit(Villager self, int villagerXp) {
		// 不写回（canonical 无源交易经验继承）
	}
}
