package com.mite.mixin;

import com.mite.content.MiteSpooked;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 {@code og.spooked_until}（{@code og.java:29}）+ {@code isSpooked():1420-1425}，挂到现代 {@code Mob}。
 * 受惊状态由爆炸（{@code abr:201-205}）与同类传播（{@code EntityLivestock:277-291}）写入，见 {@link MiteSpooked}。
 *
 * <p>存档：{@code og} 是 mob 基类，故 {@code spooked_until} 对**每个** mob 都写（{@code og.java:331} 无条件写 long），
 * 读时按 {@code og.java:392-394} 的 {@code b("spooked_until")} 键存在性判定；缺键（旧存档）等价于「未受惊」。</p>
 */
@Mixin(Mob.class)
public abstract class MobSpookedMixin implements MiteSpooked {
	@Unique private long mite$spookedUntil;
	@Unique private boolean mite$spookedByOtherAnimal;

	@Override public long mite$getSpookedUntil() {
		return this.mite$spookedUntil;
	}

	@Override public void mite$setSpookedUntil(long value) {
		this.mite$spookedUntil = value;
	}

	/** R196 {@code og.isSpooked():1420-1425}：{@code spooked_until > world.I()} 才算受惊，否则清零。 */
	@Override public boolean mite$isSpooked() {
		Mob self = (Mob) (Object) this;
		boolean spooked = this.mite$spookedUntil > self.level().getGameTime();
		if (!spooked) {
			this.mite$spookedUntil = 0L;
		}
		return spooked;
	}

	@Override public boolean mite$hasBeenSpookedByOtherAnimal() {
		return this.mite$spookedByOtherAnimal;
	}

	@Override public void mite$setSpookedByOtherAnimal(boolean value) {
		this.mite$spookedByOtherAnimal = value;
	}

	/** R196 {@code og.b(NBTTagCompound):331}：{@code spooked_until} 以 long 无条件写入。 */
	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void mite$saveSpooked(ValueOutput output, CallbackInfo ci) {
		output.putLong("spooked_until", this.mite$spookedUntil);
	}

	/**
	 * R196 {@code og.a(NBTTagCompound):392-394}：读时先查键存在，缺键则不覆盖默认值。
	 * 现代等价 = {@code getLongOr(..., 0L)}（缺键返回 0 = 未受惊，不抛异常）。
	 */
	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$readSpooked(ValueInput input, CallbackInfo ci) {
		this.mite$spookedUntil = input.getLongOr("spooked_until", 0L);
	}
}
