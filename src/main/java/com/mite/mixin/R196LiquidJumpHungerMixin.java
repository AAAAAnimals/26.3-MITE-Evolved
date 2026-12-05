package com.mite.mixin;

import com.mite.content.MiteFluidQuery;
import com.mite.food.MiteActivityHunger;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Input;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 主线 03「液体起跳耗饥饿」：canonical {@code of.java:2092-2106}（{@code EntityLivingBase.onLivingUpdate} 的
 * {@code "jump"} 段，每 tick 一次）：
 *
 * <pre>
 * 2092 if (this.bd) {                                             // 跳跃键
 * 2093    if (!(this instanceof EntityCubic) &amp;&amp; (this.H() || this.J())) {   // 在水果 or 岩浆里
 * 2094       if (this.o == null) {                                 // 未骑乘
 * 2095          ... material_at_feet / in_waterfall / swim_modifier ...  // 物理，见下
 * 2102          if (this instanceof uf) {
 * 2103             uf player = (uf)this;
 * 2104             if (this.q.I) {                                 // 客户端世界
 * 2105                player.addHungerClientSide(0.01F);           // ← 定值 0.01F，**不乘耐力**
 * 2106             }
 * </pre>
 *
 * <p>{@code H()} = {@code nn.java:1368} {@code return this.ae;}（盒内有水材质）；
 * {@code J()} = {@code nn.java:1444} {@code return this.q.a(this.E.b(-0.1F, -0.4F, -0.1F), akc.i);}（脚下盒内是岩浆材质）。
 * 端口按本仓 NF-018 的材质口径取同义实现：{@link MiteFluidQuery#scanWaterBox}（{@code includePrecipitation=false}
 * 只做材质那一段，即 {@code ae} 语义）与 {@link MiteFluidQuery#isInLava}（{@code J()} 的二参贴边取整版本），
 * 不用现代 {@code isInWater()/isInLava()} 的流体态口径。
 *
 * <p>另两条门：{@code of.java:2072-2076} 当 {@code bc()}（{@code :1528-1530 aN() <= 0.0F}，即生命值归零）时
 * 会把 {@code bd} 清零 ⇒ 端口加 {@code isDeadOrDying()}；{@code EntityCubic} 是 MITE 自有实体，
 * 玩家永远不是它的实例，故该否定条件恒真、无需移植。
 *
 * <p>时序：canonical 在把 {@code this.y += 0.04 * swim_modifier}（{@code :2129}）之前结算，端口挂在
 * {@code aiStep} 尾部（每 tick 一次，与 canonical 同频）；饥饿值本身与物理先后无耦合。
 */
@Mixin(LivingEntity.class)
public class R196LiquidJumpHungerMixin {
	@Inject(method = "aiStep", at = @At("TAIL"))
	private void mite$liquidJumpHunger(CallbackInfo ci) {
		if (!((Object)this instanceof ServerPlayer player)) return;

		Input input = player.getLastClientInput();
		// canonical :2092 `if (this.bd)`：跳跃键按住；服务端 ServerPlayer 的 jumping 标志从不置位
		// （只有 LocalPlayer:679 会 setJumping），故只能读客户端输入包。
		if (!input.jump()) return;

		// canonical :2094 `if (this.o == null)`：骑乘时走 uf.java:1693-1695 的骑船分支，不走这里。
		if (player.getVehicle() != null) return;

		// canonical :2072-2076：生命值 <= 0 时 bd 被清空。
		if (player.isDeadOrDying()) return;

		// canonical :2093 `this.H() || this.J()`。
		if (!MiteFluidQuery.scanWaterBox(player.level(), player.getBoundingBox(), false)
				&& !MiteFluidQuery.isInLava(player)) return;

		// canonical :2105 `player.addHungerClientSide(0.01F)` —— 定值，不乘耐力。
		MiteActivityHunger.addRaw(player, 0.01F);
	}
}
