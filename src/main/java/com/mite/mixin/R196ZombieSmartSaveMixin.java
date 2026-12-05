package com.mite.mixin;

import com.mite.content.MiteZombieSmart;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-240：僵尸 {@code is_smart} 的 NBT 持久化（canonical {@code tw:218} 写 / {@code tw:236} 读）。
 *
 * <p>26.3 的 {@code addAdditionalSaveData}/{@code readAdditionalSaveData} 声明在 {@code Mob}（{@code Zombie}
 * 未覆写），故本 mixin 作用于 {@code Mob} 并以 {@code instanceof Zombie && instanceof MiteZombieSmart} 门控。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(Mob.class)
public abstract class R196ZombieSmartSaveMixin {
	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void mite$saveSmart(ValueOutput output, CallbackInfo ci) {
		if (((Object) this) instanceof Zombie && ((Object) this) instanceof MiteZombieSmart smart) {
			output.putBoolean("is_smart", smart.mite$isSmart());
		}
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$readSmart(ValueInput input, CallbackInfo ci) {
		if (((Object) this) instanceof Zombie && ((Object) this) instanceof MiteZombieSmart smart) {
			smart.mite$setSmart(input.getBooleanOr("is_smart", false));
		}
	}
}
