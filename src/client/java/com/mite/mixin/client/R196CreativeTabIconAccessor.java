package com.mite.mixin.client;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTab;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * O-214：R196 页背景图（{@code ww.java:10,16} 的 {@code a(String)}）。
 *
 * <p>只写 {@code CreativeModeTab.backgroundTexture}（`CreativeModeTab.java:15`，非 final，Identifier 值），
 * **不涉及 ItemStack**。页图标自 O-222 起改由 {@link R196CreativeTabIconOverlayMixin} 在
 * {@code getIconItem()} 调用期惰性构造，不再使用 iconItemStack 访问器。
 */
@Mixin(CreativeModeTab.class)
public interface R196CreativeTabIconAccessor {
	@Accessor("backgroundTexture")
	void mite$setBackgroundTexture(Identifier texture);
}
