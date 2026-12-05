package com.mite.mixin.client;

import com.mite.world.map.MiteMapPalette;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 地图纹理的 R196 像素化（{@code avv.java:22-43}）。
 *
 * <p>canonical {@code avv}（客户端 {@code MapData} 的 128×128 ARGB 缓冲）：
 * <pre>
 * for (int var4 = 0; var4 &lt; 16384; var4++) {
 *    byte var5 = var3.e[var4];                       // 打包像素：索引*4 + 明暗
 *    if (var5 / 4 == 0) {
 *       this.c[var4] = ((var4 + var4 / 128 &amp; 1) * 8 + 16) &lt;&lt; 24;   // 索引 0 = 棋盘格半透明
 *    } else {
 *       int var6 = ake.a[var5 / 4].p;                 // 调色板 RGB
 *       int var7 = var5 &amp; 3;
 *       short var8 = 220;
 *       if (var7 == 2) var8 = 255;
 *       if (var7 == 0) var8 = 180;
 *       this.c[var4] = 0xFF000000 | (var6 &gt;&gt; 16 &amp; 0xFF) * var8 / 255 &lt;&lt; 16
 *                                 | (var6 &gt;&gt; 8 &amp; 0xFF) * var8 / 255 &lt;&lt; 8
 *                                 | (var6 &amp; 0xFF) * var8 / 255;
 *    }
 * }
 * </pre>
 *
 * <p>现代 {@code MapTextureManager$MapInstance.updateTextureIfNeeded()}（{@code MapTextureManager.java:82-96}）
 * 只用 {@code MapColor.getColorFromPackedId}，既拿不到像素下标（棋盘格）也不是 R196 调色板，
 * 因此整体接管该方法；映射细节见 {@link MiteMapPalette#argb(byte, int)}。
 */
@Mixin(targets = "net.minecraft.client.resources.MapTextureManager$MapInstance")
public abstract class R196MapTextureMixin {
    @Shadow
    private MapItemSavedData data;

    @Shadow
    private DynamicTexture texture;

    @Shadow
    private boolean requiresUpload;

    @Inject(method = "updateTextureIfNeeded", at = @At("HEAD"), cancellable = true)
    private void mite$r196UpdateTexture(final CallbackInfo ci) {
        if (!this.requiresUpload) {
            return;
        }
        final NativeImage pixels = this.texture.getPixels();
        for (int i = 0; i < 128 * 128; i++) {
            pixels.setPixel(i & 127, i >> 7, MiteMapPalette.argb(this.data.colors[i], i));
        }
        this.texture.upload();
        this.requiresUpload = false;
        ci.cancel();
    }
}
