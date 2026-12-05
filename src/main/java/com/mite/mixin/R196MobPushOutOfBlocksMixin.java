package com.mite.mixin;

import com.mite.content.MiteLivestock;
import com.mite.content.R196PushOutOfBlocks;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A-69：{@code nn.pushOutOfBlocks}（{@code nn.java:2231-2322}）剩余两处 canonical 调用点的落地。
 *
 * <h2>1. 生物在墙内受伤先推挤（{@code og.java:1677-1684}）</h2>
 *
 * <pre>
 * 1677: public EntityDamageResult attackEntityFrom(Damage damage) {
 * 1678:    if (damage.getSource() == nb.d &amp;&amp; this.ac &lt; 3) {   // nb.d = 窒息/墙内伤害
 * 1679:       this.pushOutOfBlocks();
 * 1680:       return null;                                          // 不结算伤害
 * 1681:    }
 * 1682:    else return super.attackEntityFrom(damage);
 * </pre>
 *
 * <p>26.3 的墙内窒息走 {@code LivingEntity.baseTick:429-430 → hurtServer(level, damageSources().inWall(), 1.0F)}，
 * 故注入 {@code hurtServer} HEAD：来源为 {@link DamageTypes#IN_WALL} 且 {@code tickCount < 3} 时先推挤并取消本次伤害
 * （= 返回 false，canonical 的 `return null`）。canonical 该覆写在 {@code og}（= EntityMob）上，端口以
 * {@code instanceof Mob} 对齐（26.3 {@code Player} 不是 {@code Mob}，玩家路径不受影响）。</p>
 *
 * <h2>2. 家畜每 tick 推挤（{@code of.java:1916-1918}）</h2>
 *
 * <pre>
 * 1916: if (this instanceof EntityLivestock) {
 * 1917:    this.pushOutOfBlocks();
 * 1918: }
 * </pre>
 *
 * <p>位于 {@code of.onLivingUpdate}（AI/移动之后、头部转向之前）。端口注入 {@code LivingEntity.tick} TAIL
 * （= 本 tick 的 AI/移动/碰撞都已处理完），仅对 {@link MiteLivestock#isR196Livestock} 为真的四类家畜
 * （鸡/牛（含蘑菇牛）/猪/羊）调用。返回值不参与判定（canonical 同样丢弃）。</p>
 */
@Mixin(LivingEntity.class)
public abstract class R196MobPushOutOfBlocksMixin {
	@Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
	private void mite$r196PushOutWhenInWallDamage(ServerLevel level, DamageSource source, float damage,
			CallbackInfoReturnable<Boolean> cir) {
		LivingEntity self = (LivingEntity) (Object) this;
		// og:1678 `damage.getSource() == nb.d && this.ac < 3`（ac = ticksExisted ⇒ 26.3 tickCount）。
		if (self.tickCount < 3 && self instanceof Mob && source.is(DamageTypes.IN_WALL)) {
			R196PushOutOfBlocks.push(self); // og:1679
			cir.setReturnValue(false);      // og:1680 `return null`：本次伤害不结算
		}
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$r196LivestockPushOutOfBlocks(CallbackInfo ci) {
		LivingEntity self = (LivingEntity) (Object) this;
		// of:1916-1918
		if (MiteLivestock.isR196Livestock(self)) {
			R196PushOutOfBlocks.push(self);
		}
	}
}
