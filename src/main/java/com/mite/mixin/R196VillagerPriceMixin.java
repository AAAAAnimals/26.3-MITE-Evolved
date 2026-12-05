package com.mite.mixin;

import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 村民价格**固定**（无现代「声望→价格」机制）。
 *
 * <p>R196 交易价格在 {@code ub.q(int):306-423} 生成时由 {@code bC} 区间一次性确定（{@code abl} 无声望字段）。
 * 成交后 {@code ub:87} 的 {@code abl.a(nextInt(6)+nextInt(6)+2)} **不是「价格浮动」**：{@code abl.a(int):57-59} 体为
 * {@code this.e += par1}（**提高「使用上限」**；{@code f()=d++} 记使用、{@code g()=d>=e} 判用尽、{@code h()=d=e} 归零），
 * 且**仅在 {@code abl.g()}（用尽）时**被调用 ⇒ 语义 = 「用尽后抬升上限」。端口落点**已实现**：
 * {@code content/MiteMerchantOfferState}（保留 uses 地改持久上限）+ {@code R196MerchantOfferStateMixin} + {@code R196VillagerRestockMixin}。
 * 现代的 {@code updateSpecialPrices}（{@code Villager:411-...} 用 gossip 声望 + 村庄英雄效果调整
 * {@code specialPriceDiff}）在 R196 无对应 → 取消（同时完成 {@code resetSpecialPrices} 归零）。
 *
 * <p><b>登记（未完成）</b>：{@code abm}/GUI 层的声望显示、铁傀儡对声望 ≤ −15 玩家的敌对
 * （R196 {@code rj.d:311-313} + {@code rj.c:220-238}）待 R196 村庄声望载体定案后另接。
 */
@Mixin(Villager.class)
public abstract class R196VillagerPriceMixin {
	@Inject(method = "updateSpecialPrices", at = @At("HEAD"), cancellable = true)
	private void mite$r196FixedPrices(Player player, CallbackInfo ci) {
		ci.cancel();
	}
}
