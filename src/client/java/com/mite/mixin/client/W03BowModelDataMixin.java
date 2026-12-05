package com.mite.mixin.client;

import com.mite.client.MiteBowModelData;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * F-0296 残差 ①：拉弓时把「本次会射出的箭族」写进弓栈的 {@code CUSTOM_MODEL_DATA}，供
 * {@code assets/mite/items/{ancient_metal,mithril}_bow.json} 的
 * {@code select(property: minecraft:custom_model_data, index: 0)} 分派到对应族的拉弓贴图。
 *
 * <p>挂点：宿主 {@code LivingEntity.updatingUsingItem()} 每 tick 在使用中调用
 * {@code updateUsingItem(ItemStack)}（{@code reference/mc-26.3-src/net/minecraft/world/entity/LivingEntity.java:3428-3437}
 * → {@code :3473-3478}），在 {@code TAIL} 取值即「本 tick 正在使用的那一格」。
 *
 * <p>只写客户端（{@link MiteBowModelData#applyFamily} 内另有 {@code level().isClientSide()} 双保险）：
 * 该组件纯属渲染分派，服务端不读，故不下发、不影响存档语义。
 *
 * <p><b>注册</b>：本类位于 {@code src/client/java} 源集，需由主窗在 {@code mite.mixins.json} 的
 * client 段登记 {@code "com.mite.mixin.client.W03BowModelDataMixin"} 后才会生效（本窗不碰该 json）。
 */
@Mixin(LivingEntity.class)
public class W03BowModelDataMixin {
	@Inject(method = "updateUsingItem", at = @At("TAIL"))
	private void mite$writeBowFamilyModelData(final ItemStack useItem, final CallbackInfo ci) {
		LivingEntity self = (LivingEntity) (Object) this;

		if (!self.level().isClientSide()) {
			return;
		}

		MiteBowModelData.applyFamily(self, useItem);
	}
}
