package com.mite.mixin.client;

import net.minecraft.client.gui.components.tabs.GridLayoutTab;
import net.minecraft.client.gui.layouts.GridLayout;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 工单 #45：暴露 {@code GridLayoutTab.layout}（{@code protected final}），使
 * {@link MiteCreateWorldGameTabMixin} 能在 {@code CreateWorldScreen$GameTab} 构造末尾追加一个
 * CycleButton（与既有 gameMode/difficulty/allowCommands 同一网格）。
 */
@Mixin(GridLayoutTab.class)
public interface MiteGridLayoutTabAccessor {
	@Accessor("layout")
	GridLayout mite$layout();
}
