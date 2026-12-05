package com.mite.mixin;

import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 村民成交结算钩子。
 *
 * <p><b>移植注</b>：26.3 的 {@code notifyTrade} 声明于 {@code AbstractVillager}
 * （{@code javap net.minecraft.world.entity.npc.villager.AbstractVillager} 可证；{@code Villager} 未声明），
 * Mixin 的 {@code method=} 不解析父类，故本 mixin 挂 {@code AbstractVillager} 并以 {@code instanceof Villager}
 * 门控，避免影响流浪商人等其它 {@code AbstractVillager} 子类。
 */
@Mixin(AbstractVillager.class)
public abstract class R196VillagerNotifyTradeMixin {
	/**
	 * R196 {@code ub.a(abl):261-273}：成交设置 `bv = 40; bw = true; by = 玩家名`；
	 * **不在此处**追加交易——R196 的 `q(1)` 追加发生在 40 tick 后 `bk()` 的结算里
	 * （见 {@code R196VillagerVillageMixin.mite$onTradeCompleted} 与 {@code ub.bk():80-100}）。
	 */
	@Inject(method = "notifyTrade", at = @At("TAIL"))
	private void mite$r196AppendTrade(MerchantOffer offer, CallbackInfo ci) {
		if (!((Object) this instanceof Villager self)) {
			return;
		}

		// ub:265 / abl:43-46: compare item identities, ignoring counts and tags.
		var offers = self.getOffers();
		if (offers.isEmpty()) {
			return;
		}
		MerchantOffer last = offers.get(offers.size() - 1);
		if (com.mite.content.MiteMerchantRecipes.sameItems(offer, last)
				&& self instanceof com.mite.content.MiteVillageVillager village) {
			village.mite$onTradeCompleted(self.getTradingPlayer() == null
					? null : self.getTradingPlayer().getGameProfile().name());
		}

		// O-146 / 11-01 canonical ub.a(abl):275-277：玩家把**绿宝石**交给村民时 acumulate Riches。
		//   if (par1MerchantRecipe.a().d == yc.bJ.cv) { this.bx = this.bx + par1MerchantRecipe.a().b; }
		//   yc:137 yc.bJ = new ItemRock(132, akc.emerald, "emerald")  ⇒ 绿宝石；.b = 堆叠数量。
		// 现代 `getCostA()` 是**夹取后**的生效代价（`getModifiedCostCount` 会按堆叠上限夹 19→16），
		// 而 R196 `abl.a().b` 读的是**入表时写死的存量数**，故这里取 `getBaseCostA()`。**无随机、无次数变化**。
		if (offer.getBaseCostA().is(Items.EMERALD)) {
			this.mite$riches += offer.getBaseCostA().getCount();
		}
	}

	/**
	 * O-146 / 11-01：R196 {@code ub:15 private int bx;} + NBT {@code ub:135 a("Riches", bx)} / {@code ub:145 bx = e("Riches")}。
	 *
	 * <p><b>如实声明（重要）</b>：canonical 全树中 {@code bx} **只有**声明、NBT 存读与上面这一处自增
	 * （`ub.java` 的 `bx` 仅出现在 `15/135/145/276`）——**没有任何读取端把它算进价格**；`abl.a(int):57-59`
	 * 改的是 `this.e`（**最大使用次数**，需求），不是价格；`abl.f()/g()/h():53-67` 也只动 uses/上限。
	 * 故本项落地的是「Riches 状态 + NBT + 绿宝石增量」这一 R196 **真实存在**的部分，**不是**「价格浮动已实现」。
	 * 若 T1-126 §2 的「价格浮动」另有 canonical 依据（文件+行号），照该处补。
	 */
	@Unique
	private int mite$riches;

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void mite$saveRiches(ValueOutput output, CallbackInfo ci) {
		if (!((Object) this instanceof Villager)) {
			return;
		}

		output.putInt("Riches", this.mite$riches);   // ub:135
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$readRiches(ValueInput input, CallbackInfo ci) {
		if (!((Object) this instanceof Villager)) {
			return;
		}

		// ub:145；缺键 ⇒ 0（老存档/新档不炸，不要在 readAdditionalSaveData 里用会抛异常的取值）。
		this.mite$riches = input.getIntOr("Riches", 0);
	}
}
