package com.mite.mixin;

import java.util.ArrayList;
import java.util.List;

import com.mite.content.MiteMerchantRecipes;
import com.mite.content.MiteProfessionHolder;
import com.mite.content.MiteVillagerTrades;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 村民交易接入（{@code ub.q(int):306-423}）：以 R196 职业编号（{@link MiteProfessionHolder}）构建交易池，
 * 初始取 1 条（R196 {@code q(1)}）追加写入 offers；每次成交后再生成一份新池（`bA` 随现有条数增长，见
 * {@link MiteVillagerTrades#buildPool}）并追加 1 条，替换现代的 {@code TradeSet} 数据驱动交易。
 *
 * <p><b>A04 修复</b>：R196 村民**无职业等级、成交不发经验球**（{@code ub.a(abl):261-277} 只增 uses、放 yes 声、
 * 对末条置 40 tick 冷却）。故①在 {@code Villager.rewardTradeXp:556-572} HEAD 取消现代成交 XP/升级副作用，
 * 阻断 {@code villagerXp} 累积 → {@code shouldIncreaseLevel} → {@code increaseMerchantCareer:689-691} →
 * {@code updateTrades} 的整表重建；②{@code updateTrades} 改为在**现有**列表上追加 1 条（{@link
 * MiteMerchantRecipes#addOrReplace}），不再 `new MerchantOffers()` 覆盖整张列表。此后再无「村民只剩 1 条交易」。
 *
 * <p><b>登记（近似/未完成）</b>：①R196 `Collections.shuffle` 用全局 `java.util.Random`（非实体随机源）→ 端口沿用（非确定）；
 * ②R196 Riches（{@code ub.a(abl):275-277} 的 `bx`）与价格浮动（{@code abl.a(int)}）未接；③附魔交易（书/装备）依赖 07 附魔选择未接；
 * ④offer 构造的 xp=2/priceMultiplier=0.05（{@link MiteVillagerTrades}）在现代字段上保留；成交路径已由①截断，不产生额外随机/经验球。
 */
// O-149 / D-0063（事实陈述，**取代上面那条「未接」注记**）：R196 的 Riches（ub.bx）**只写不读** ——
// :15 声明 / :135 NBT 写 / :145 NBT 读 / :276 成交自增（交绿宝石时 += 数量），全库无任何读取端把它算进价格；
// abl.a(int):57-59 改的是**最大使用次数**（abl.d/e/f/g/h），与价格无关。
// ⇒ 「价格随声望浮动」在 R196 **原版不存在**（作者未写完的半成品，与技能同类），GM 裁定 **不实现**（D-0063）。
@Mixin(Villager.class)
public abstract class R196VillagerTradesMixin {
	/** ub:416 only creates the trade list when absent; job-site Brain must not clear it. */
	@org.spongepowered.asm.mixin.injection.Redirect(method = "setVillagerData",
			at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/npc/villager/Villager;offers:Lnet/minecraft/world/item/trading/MerchantOffers;", opcode = 181))
	private void mite$preserveR196Offers(Villager self, MerchantOffers discarded) {
		// Preserve existing uses/maxUses and the canonical integer profession attachment.
	}

	@Inject(method = "updateTrades", at = @At("HEAD"), cancellable = true)
	private void mite$r196Trades(ServerLevel level, CallbackInfo ci) {
		Villager self = (Villager) (Object) this;
		ci.cancel();

		// R196 q(1)：在**现有**列表上追加 1 条（`bA` 由现有条数决定），不整体覆盖。
		MerchantOffers offers = self.getOffers();
		List<MerchantOffer> pool = mite$pool(self, offers.size());

		if (!pool.isEmpty()) {
			MiteMerchantRecipes.addOrReplace(offers, pool.get(0));
		}
	}

	/**
	 * R196 {@code ub.a(abl):261-277} 成交结算**不含**现代成交 XP、职业等级或经验球。取消
	 * {@code Villager.rewardTradeXp:556-572} 即阻断 {@code villagerXp} 累积与升级 → {@code updateTrades} 重建。
	 * （原文：{@code int popXp = 3 + this.random.nextInt(4);} 每次成交消耗 {@code nextInt(4)} 并发经验球。）
	 */
	@Inject(method = "rewardTradeXp", at = @At("HEAD"), cancellable = true)
	private void mite$r196NoTradeXp(MerchantOffer offer, CallbackInfo ci) {
		ci.cancel();
	}

	// 注：成交钩子（notifyTrade）声明于 AbstractVillager，已拆到
	// {@link R196VillagerNotifyTradeMixin}（Mixin 的 method= 不解析父类）。

	private static List<MerchantOffer> mite$pool(Villager self, int existingTrades) {
		int profession = self instanceof MiteProfessionHolder holder
				? holder.mite$getProfessionId().orElse(0)
				: 0;
		List<MerchantOffer> pool = new ArrayList<>();

		for (MerchantOffer candidate : MiteVillagerTrades.buildPool(profession, self.getRandom(), existingTrades,
				self.level().registryAccess())) {
			if (candidate != null) {
				pool.add(candidate);
			}
		}

		return pool;
	}
}
