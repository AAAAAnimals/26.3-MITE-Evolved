package com.mite.mixin;

import com.mite.content.MiteFluidQuery;
import com.mite.food.MiteActivityHunger;
import com.mite.food.MiteFoodData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * {@code uf.j(double,double,double):1646-1696}（R196 的移动饥饿）。统计保留，活动消耗写入实际 MITE 饥饿引擎。
 *
 * <p>NF-018：两条水分支改材质口径（canonical 全用 {@code akc.h} 方块材质，不用平台流体态）——
 * {@code :1648 this.a(akc.h)} 是「眼睛泡在水材质里」，由 {@link MiteFluidQuery#isInsideOfMaterial}
 * 承担（{@code nn:1410-1423}，液面 {@code y + 1 - meta/9}）；{@code :1656 this.H()} 是「盒内有水材质」，
 * 由 {@code MiteFluidQuery.scanWater(skewWaterBox(bbox))} 承担（{@code nn.I():1388-1407}）。
 * 现代 {@code isEyeInFluid}/{@code isInWater} 走流体态且把 waterlogged 也算水，会与 canonical 分叉。
 *
 * <p>骑乘分支见下方 {@code mite$boatRowingHunger}（{@code uf.java:1693-1695}）：canonical 里
 * {@code this.o != null} 时前四支全部不生效，只走骑船那一条，故 {@code checkMovementStatistics} 的
 * 「骑乘直接 return」保持不变。
 */
@Mixin(ServerPlayer.class)
public class PlayerMovementHungerMixin {
	@Redirect(method = "checkMovementStatistics", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerPlayer;causeFoodExhaustion(F)V"))
	private void mite$replaceModernMovementExhaustion(ServerPlayer player, float amount) {
		// 现代游泳/疾跑数值与R196不同，由下方同一入口结算。
	}

	@Inject(method = "checkMovementStatistics", at = @At("TAIL"))
	private void mite$movementHunger(double dx, double dy, double dz, CallbackInfo ci) {
		ServerPlayer player = (ServerPlayer)(Object)this;
		if (player.isPassenger() || player.isSpectator() || player.getAbilities().invulnerable
				|| player.getAbilities().instabuild || !(player.getFoodData() instanceof MiteFoodData food)) return;
		float hunger = 0.0F;
		if (MiteFluidQuery.isInsideOfMaterial(player, Blocks.WATER)) {
			int distance = Math.round((float)Math.sqrt(dx * dx + dy * dy + dz * dz) * 100.0F);
			if (distance > 0) hunger = 0.015F * distance * 0.01F;
		} else if (MiteFluidQuery.scanWater(MiteFluidQuery.skewWaterBox(player.getBoundingBox()), null, player.level(), false)) {
			int distance = Math.round((float)Math.sqrt(dx * dx + dz * dz) * 100.0F);
			if (distance > 0) hunger = 0.015F * distance * 0.01F;
		} else if (player.onClimbable()) {
			if (dy > 0.0) hunger = (float)dy / 10.0F;
		} else if (player.onGround()) {
			int distance = Math.round((float)Math.sqrt(dx * dx + dz * dz) * 100.0F);
			if (player.isSleeping()) distance = 0;
			if (distance > 0) hunger = player.isSprinting() ? 0.05F * distance * 0.01F : 0.01F * distance * 0.01F;
		}
		if (hunger != 0.0F) food.mite$stats().addHunger(hunger);
	}

	/**
	 * 骑船饥饿，canonical {@code uf.java:1693-1695}：
	 *
	 * <pre>
	 * 1693 } else if (this.o instanceof sq &amp;&amp; this.onClient() &amp;&amp; this.bf != 0.0F) {
	 * 1694    this.addHungerClientSide(Math.abs(this.bf) * 0.01F);   // **不乘耐力**
	 * 1695 }
	 * </pre>
	 *
	 * <p>语义对齐：{@code sq} = R196 的 {@code EntityBoat}，26.3 对应 {@link AbstractBoat}
	 * （覆盖 Boat/Raft/ChestBoat/ChestRaft；木筏是 R196 之后才有的载具，属同语义外延）；
	 * {@code this.bf} = 骑乘转向包的 {@code moveForward}（由 {@code jv.java:1324-1337} 在骑乘时写入），
	 * 26.3 服务端拿不到模拟量，只能取 {@link ServerPlayer#getLastClientInput()} 的数字前/后输入
	 * （{@code LocalPlayer.java:269-272} 在骑乘分支之前就发了输入包，故骑船时同样有效）。
	 *
	 * <p>频率：canonical 在 {@code uf.e → uf.j} 里**每 tick 一次**，而
	 * {@code checkMovementStatistics} 每移动包都会被调（同 tick 可能多次），故这条挂在 {@code tick} 尾部，
	 * 不放进上方方法。{@code onClient()} 在端口按既有约定落在服务端结算（MITE 饥饿在 26.3 为服务端权威）。
	 */
	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$boatRowingHunger(CallbackInfo ci) {
		ServerPlayer player = (ServerPlayer)(Object)this;
		if (!(player.getVehicle() instanceof AbstractBoat)) return;
		Input input = player.getLastClientInput();
		// of:2141-2144 damps bf before virtual e(), then uf:1638 -> j:1694 charges its magnitude.
		float forward = input.forward() == input.backward() ? 0.0F : (input.forward() ? 1.0F : -1.0F) * 0.98F;
		if (forward == 0.0F) return;
		MiteActivityHunger.addRaw(player, Math.abs(forward) * 0.01F);
	}
}
