package com.mite.mixin;

import net.minecraft.world.entity.item.ItemEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 访问 {@code ItemEntity.pickupDelay}（26.3 {@code ItemEntity.java:51 private int pickupDelay}）。
 *
 * <p>canonical {@code EntityGelatinousCube.c():386-388}（{@code if (entity_item.b < 60) entity_item.b = 60;}）与
 * {@code ss.convertItem:241-259}（拆分件**拷父体 {@code b}**）都需要**先读**当前拾取延迟再决定写入；现代只有
 * {@code setPickUpDelay(int)}（{@code ItemEntity:413-415}）与布尔 {@code hasPickUpDelay()}（{@code :417-419}，
 * 不能还原剩余值）⇒ 挂**只读** accessor。
 *
 * <p>{@code 32767} 是「无限拾取延迟」哨兵（{@code ItemEntity:45 INFINITE_PICKUP_DELAY}）；调用方必须**不**把它缩短为 60。
 */
@Mixin(ItemEntity.class)
public interface ItemEntityPickupDelayAccessor {
	@Accessor("pickupDelay")
	int mite$getPickupDelay();
}
