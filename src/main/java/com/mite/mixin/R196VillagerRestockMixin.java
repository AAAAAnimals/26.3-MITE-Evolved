package com.mite.mixin;

import net.minecraft.world.entity.npc.villager.Villager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 村民**无现代补货/需求**机制（A05 / A03 剩余入口）。
 *
 * <p>现代（26.3）：
 * <ul>
 *   <li>{@code Villager.restock:337-351}（工作地点 AI {@code WorkAtPoi:41-42} 触发）：
 *       {@code updateDemand()} + 对全部 offer {@code resetUses()}（**把 uses 清 0**）+ 记账；</li>
 *   <li>{@code Villager.catchUpDemand:387-403}（{@code shouldRestock}/{@code resetNumberOfRestocks:892-895} 触发）：
 *       同样 {@code resetUses()} + 多次 {@code updateDemand()}；</li>
 *   <li>{@code MerchantOffer.updateDemand:145-147} 累加 {@code demand}，经 {@code priceMultiplier}
 *       （端口 offer = 0.05）改变实际成本。</li>
 * </ul>
 *
 * <p>R196 canonical：没有补货/需求概念——{@code ub.bk():80-100} 只在成交 40 tick 后对**耗尽项**增加
 * {@code maxUses}（{@code abl.a(int):57-62} 增上限、**保留 uses**，见 {@link R196MerchantOfferStateMixin}），
 * 并 {@code q(1)} 追加 1 条；价格在 {@code ub.q(int)} 生成时由 {@code bC} 区间一次性确定。故此处
 * 取消 {@code restock}/{@code catchUpDemand}：既不重置 uses、也不累积 demand/改价。
 *
 * <p>注入落点为方法名（{@code restock} 为 public、{@code catchUpDemand} 为 private，同 26.3 源）。
 * 未游戏验证。
 */
@Mixin(Villager.class)
public abstract class R196VillagerRestockMixin {
	/** R196 无补货：取消现代 {@code Villager.restock()}（{@code WorkAtPoi} 路径）。 */
	@Inject(method = "restock", at = @At("HEAD"), cancellable = true)
	private void mite$r196NoRestock(CallbackInfo ci) {
		ci.cancel();
	}

	/** R196 无需求累积：取消现代 {@code Villager.catchUpDemand()}（跨日路径）。 */
	@Inject(method = "catchUpDemand", at = @At("HEAD"), cancellable = true)
	private void mite$r196NoCatchUpDemand(CallbackInfo ci) {
		ci.cancel();
	}
}
