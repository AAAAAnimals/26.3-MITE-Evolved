package com.mite.mixin;

import com.mite.content.MiteArmorProtection;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * R196 {@code aau.e}（Fire Protection）降低**燃烧时间**。出处：{@code nn.java:618-627}（{@code d(int)}）与
 * {@code abg.java:146-153}（{@code abg.a(nn entity, int ticks)}）：
 *
 * <pre>
 * nn.d(int seconds):  ticks = seconds*20 + 10;  ticks = abg.a(this, ticks);  if (d &lt; ticks) d = ticks;
 * abg.a(nn,int ticks): level = aaw.a(aau.e.z, entity.ae());  if (level &gt; 0) ticks -= ls.d(ticks * level * 0.15F);
 * </pre>
 *
 * <p>现代对应点火入口 {@code Entity.igniteForTicks(int)}（{@code Entity.java:659-664}，语义同 R196 的
 * {@code if (d &lt; ticks) d = ticks}；“秒→刻”换算 {@code igniteForSeconds} 为 {@code floor(seconds*20)}）。
 * 秒数入口恢复 >=1 和 +10；刻数入口只执行一次减时。实体可燃资格另由火伤映射处理。
 */
@Mixin(Entity.class)
public class EntityFireProtectionMixin implements com.mite.content.MiteFireSpreadingState {
	@org.spongepowered.asm.mixin.Unique
	private int mite$increasedFireSpreadTicks;

	@Override public int mite$increasedFireSpreadTicks() { return mite$increasedFireSpreadTicks; }
	@Override public void mite$setIncreasedFireSpreadTicks(int ticks) { mite$increasedFireSpreadTicks = ticks; }

	@org.spongepowered.asm.mixin.injection.Inject(method = "baseTick", at = @At("TAIL"))
	private void mite$spreadEntityFire(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		com.mite.content.MiteFireSpread.spreadFromEntity((Entity) (Object) this, mite$increasedFireSpreadTicks);
		// og:200-210 decrements once after the whole mob update, in MobCactusPanicMixin.tick.
		// Decrementing here as well shortened the tree-fire boost twice per world frame.
	}
	// nn.d(int):618-627. Only seconds conversion gains ten ticks; tick callers do not.
	@org.spongepowered.asm.mixin.injection.Inject(method = "igniteForSeconds", at = @At("HEAD"), cancellable = true)
	private void mite$seconds(float seconds, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		ci.cancel();
		if (seconds >= 1.0F) {
			((Entity) (Object) this).igniteForTicks(net.minecraft.util.Mth.floor(seconds * 20.0F) + 10);
		}
	}

	@ModifyVariable(method = "igniteForTicks", at = @At("HEAD"), argsOnly = true)
	private int mite$fireProtectionTicks(int numberOfTicks) {
		return (Object) this instanceof LivingEntity living
				? MiteArmorProtection.reduceFireDuration(living, numberOfTicks) : numberOfTicks;
	}
}
