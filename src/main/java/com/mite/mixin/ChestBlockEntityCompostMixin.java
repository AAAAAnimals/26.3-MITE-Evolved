package com.mite.mixin;

import com.mite.content.MiteCompostStore;

import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 {@code ary}（箱子 TE）的 {@code compost} 浮点状态（{@code ary:16}）持久化。
 *
 * <p>canonical：{@code ary.a(NBT):99 this.compost = tag.g("compost")}（float）、
 * {@code ary.b(NBT):117 tag.a("compost", this.compost)}（float，恒写）。
 * 端口用现代 {@code ValueInput/ValueOutput}（26.3 已改 API）；键名与前缀保持 {@code compost}。
 *
 * <p>另见 {@code ChestBlockEntityItemsInvoker} 暴露 {@code ChestBlockEntity.getItems()} 原始列表，供随机刻算法
 * 直接读写（避免 {@code Container} API 的 loot-table 解包副作用，见 {@code MiteChestComposting}）。
 */
@Mixin(ChestBlockEntity.class)
public abstract class ChestBlockEntityCompostMixin implements MiteCompostStore {
	@Unique
	private float mite$compost;

	@Override
	public float mite$getCompost() {
		return this.mite$compost;
	}

	@Override
	public void mite$setCompost(float value) {
		this.mite$compost = value;
	}

	@Inject(method = "loadAdditional", at = @At("TAIL"))
	private void mite$readCompost(ValueInput input, CallbackInfo ci) {
		this.mite$compost = input.getFloatOr("compost", 0.0F);
	}

	@Inject(method = "saveAdditional", at = @At("TAIL"))
	private void mite$saveCompost(ValueOutput output, CallbackInfo ci) {
		output.putFloat("compost", this.mite$compost);
	}
}
