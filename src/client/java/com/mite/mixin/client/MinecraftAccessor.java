package com.mite.mixin.client;

import net.minecraft.client.Minecraft;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 访问 {@link Minecraft#rightClickDelay}（R196 {@code bdc.use_button_unlock_ms} 的 tick 近似，工单 #4 override）。 */
@Mixin(Minecraft.class)
public interface MinecraftAccessor {
	@Accessor("rightClickDelay")
	int mite$getRightClickDelay();

	@Accessor("rightClickDelay")
	void mite$setRightClickDelay(int value);
}
