package com.mite.mixin;

import com.mite.content.MiteContentRemoval;
import com.mite.registry.MiteRegistryRemover;

import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A2 裁决：**附魔以 MITE/R196 为准**——原版重复项与非 R196 附魔从**附魔注册表物理注销**。
 *
 * <p>附魔注册表是**动态注册表**（按数据包 JSON 加载），加载完成前不冻结；因此在
 * {@code MappedRegistry.freeze} 的 {@code HEAD}（元素已注册、尚未冻结）调用
 * {@link MiteRegistryRemover#mite$remove} 完成物理注销，随后由既有
 * {@code MiteRegistryLoadTask}/{@code MiteJsonSanitizer} 容错处理悬挂引用与标签。
 *
 * <p>删除清单见 {@code resources/mite/remove_enchantments.txt}（含重复对与依据
 * {@code aau.java:6-43} 的 R196 附魔集合）。MITE 版（{@code mite:*}）不受影响。
 */
@Mixin(MappedRegistry.class)
@SuppressWarnings({"rawtypes", "unchecked"})
public abstract class MiteEnchantmentRemovalMixin {
	@Shadow
	private ResourceKey<? extends Registry> key;

	@Inject(method = "freeze", at = @At("HEAD"))
	private void mite$removeNonR196Enchantments(CallbackInfoReturnable<Registry> cir) {
		if (this.key == null || !this.key.equals(Registries.ENCHANTMENT) || MiteContentRemoval.REMOVED_ENCHANTMENTS.isEmpty()) {
			return;
		}

		MiteRegistryRemover remover = (MiteRegistryRemover) this;
		int removed = 0;

		for (String entry : MiteContentRemoval.REMOVED_ENCHANTMENTS) {
			if (remover.mite$remove(Identifier.parse(entry))) {
				removed++;
			}
		}

		com.mite.MiteMod.LOGGER.info("[MITE] enchantment registry: physically removed {} non-R196 enchantment(s)", removed);
	}
}
