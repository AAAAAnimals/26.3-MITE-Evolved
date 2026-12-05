package com.mite.mixin;

import com.mite.content.MiteSignatureData;

import net.minecraft.resources.RegistryOps;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.SavedDataStorage;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * S1-066 主线01：把 {@code MiteSignatureData} 的保存 token 绑定到**实际 storage 的 encode**
 * （{@code SavedDataStorage.encodeUnchecked}），而非任意普通 CODEC encode。仅对本类型生效，不影响其它 SavedData。
 */
@Mixin(SavedDataStorage.class)
public class SavedDataStorageSignatureMixin {
	@Inject(method = "encodeUnchecked", at = @At("HEAD"))
	private void mite$markSignatureEncode(SavedDataType<?> type, SavedData data, RegistryOps<Tag> ops,
			CallbackInfoReturnable<CompoundTag> cir) {
		if (data instanceof MiteSignatureData sig) {
			sig.onStorageEncode();
		}
	}
}
