package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.resources.ResourceKey;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 物品/方块组件初始化容错：
 * 1. 在 {@code runInitializers} **开始前**剔除「注册表里已不存在」的元素的初始化器——
 *    因为延迟组件的 {@code create} 会在运行期间急切解析引用（如刷怪蛋/头颅引用已删实体），
 *    仅靠返回时过滤太晚；
 * 2. 返回时再兜底过滤一次。
 */
@Mixin(DataComponentInitializers.class)
@SuppressWarnings({"rawtypes", "unchecked"})
public class DataComponentInitializersMixin {
	@Shadow
	@Final
	private List initializers;

	@Inject(method = "runInitializers", at = @At("HEAD"))
	private void mite$dropMissingInitializersBeforeRun(
			HolderLookup.Provider context,
			CallbackInfoReturnable<Map<ResourceKey<?>, DataComponentMap.Builder>> cir
	) {
		Iterator iterator = this.initializers.iterator();

		while (iterator.hasNext()) {
			Object entry = iterator.next();

			try {
				ResourceKey key = (ResourceKey) entry.getClass().getMethod("key").invoke(entry);

				if (mite$missing(context, key)) {
					iterator.remove();
				}
			} catch (Exception ignored) {
				// 取不到 key 就保留
			}
		}
	}

	@ModifyReturnValue(method = "runInitializers", at = @At("RETURN"))
	private Map<ResourceKey<?>, DataComponentMap.Builder> mite$dropMissingInitializers(
			Map<ResourceKey<?>, DataComponentMap.Builder> original, HolderLookup.Provider context
	) {
		// R196 vanilla 承载物附魔能力（`EnumEquipmentMaterial` ↔ `yc` 注册行）：在原版物品的组件补丁 map 里补
		// `DataComponents.ENCHANTABLE`（理由/值表/承载清单见 com.mite.content.MiteVanillaEnchantability 类注释）。
		// 放在剔除之前 ⇒ 缺失元素由下面的 removeIf 统一清掉（不会让 getOrThrow 抛）。
		com.mite.content.MiteVanillaEnchantability.bind(original);
		original.keySet().removeIf(key -> mite$missing(context, key));
		return original;
	}

	private static boolean mite$missing(HolderLookup.Provider context, ResourceKey key) {
		Optional<? extends HolderLookup.RegistryLookup<?>> lookup = context.lookup((ResourceKey) key.registryKey());
		return lookup.isEmpty() || ((HolderLookup.RegistryLookup) lookup.get()).get(key).isEmpty();
	}
}
