package com.mite.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.village.ReputationEventType;
import net.minecraft.world.entity.npc.villager.Villager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 村民**没有 gossip 账本**：声望只存在于村庄对象 {@code rj} 的
 * {@code private TreeMap j}（{@code rj.java:16}，玩家名 → 声望），由 {@code rj.a(String):299-302} /
 * {@code rj.a(String,int):304-309}（clamp {@code [-30,10]}）/ {@code rj.d(String):311-313}（{@code <= -15}）维护。
 *
 * <p><b>canonical 证据（无 gossip 字段/无 gossip NBT）</b>：
 * <ul>
 *   <li>{@code ub.java:6-21} 字段表只有 {@code bq/br/bs/bp/bt/bu/bv/bw/bx/by/bz/bA/bB/bC} —— {@code bp} 是
 *       {@code rj}（村庄），**没有任何 gossip 容器**；</li>
 *   <li>{@code ub.java:131-139 b(by)} 只写 {@code Profession}/{@code Riches}/{@code Offers}，
 *       {@code ub.java:141-160 a(by)} 只读同样三项 ⇒ 无 {@code Gossips}/{@code LastGossipDecay} 键；</li>
 *   <li>声望来源只有两处：受击 {@code ub.java:207-223}（玩家 {@code -1}、幼年 {@code -3}）与死亡
 *       {@code ub.java:225-244}（玩家 {@code -2}、{@code th} 族 {@code bp.h()}），以及交易
 *       {@code ub.java:94-97}（{@code bp.a(this.by, 1)} + {@code villager_pleased}）。</li>
 * </ul>
 *
 * <p><b>26.3 的重复状态</b>：{@code Villager.java:865-881 onReputationEventFrom(ReputationEventType, Entity)}
 * 是 gossip 的**唯一写入点**：
 * <pre>
 * 866-868 ZOMBIE_VILLAGER_CURED → gossips.add(uuid, MAJOR_POSITIVE, 20) + MINOR_POSITIVE, 25
 * 869-870 TRADE               → gossips.add(uuid, TRADING, 2)          // 端口已由 ub:94-97 的 +1 替代
 * 871-872 VILLAGER_HURT       → gossips.add(uuid, MINOR_NEGATIVE, 25)  // 实测攻击村民得到的 {minor_negative,25}
 * 873-874 VILLAGER_KILLED     → gossips.add(uuid, MAJOR_NEGATIVE, 25)
 * 877-880 tradingPlayer == source → updateSpecialPrices(tradingPlayer)  // 价格侧已由 R196VillagerPriceMixin 取消
 * </pre>
 * 这些写入是 R196 不存在的**第二套声望**，且与村庄声望各自记账（同一行为被记两次）。本 mixin 在 HEAD 取消，
 * 使村民内存态与 R196 一致（gossip 容器恒为空）；存档侧另有
 * {@link R196VillagerSaveTrimMixin} 丢弃 {@code Gossips}/{@code LastGossipDecay} 两个键。
 *
 * <p>**取消的副作用已核**：{@code updateSpecialPrices}（:879）本就被 {@code R196VillagerPriceMixin} 在 HEAD
 * 取消；{@code getGossips()}/{@code setGossips()} 的拷贝点已由 {@code ZombieInfectionTradeStateMixin:70-78} 与
 * {@code ZombieVillagerCureTradeStateMixin:49-57} 抑制；交易粒子/好感由 {@code R196VillagerVillageMixin:161-166}
 * 按 {@code ub:94-97} 自行补发。
 */
@Mixin(Villager.class)
public class R196VillagerGossipSuppressMixin {
	@Inject(
			method = "onReputationEventFrom(Lnet/minecraft/world/entity/ai/village/ReputationEventType;Lnet/minecraft/world/entity/Entity;)V",
			at = @At("HEAD"),
			cancellable = true)
	private void mite$suppressModernGossip(ReputationEventType type, Entity source, CallbackInfo ci) {
		// ub:7-20 无 gossip 容器；ub:131-160 无 gossip NBT ⇒ 26.3 的 gossip 记账整体不属于 R196。
		ci.cancel();
	}
}
