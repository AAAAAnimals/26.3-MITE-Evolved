package com.mite.mixin;

import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 访问 {@link LivingEntity} 的 {@code protected final EntityEquipment equipment}（S1-015-R1 最小访问器）。
 *
 * <p>用于感染成功时按 canonical {@code og.c:955-956}（{@code br[par1]=stack}）**直接写装备容器**，
 * 绕开 {@code LivingEntity.setItemSlot:2277-2278} 的 {@code onEquipItem}（692-716）副作用
 * （服务端非首次 tick 发 {@code GameEvent.UNEQUIP}、必要时装备音效）。
 * 容器直接改动仍由常规 {@code detectEquipmentUpdates:2934}（{@code tick:2779} 调用）差异检测
 * 完成同步与属性更新，见 S1-015-R1 报告证据。
 */
@Mixin(LivingEntity.class)
public interface LivingEntityEquipmentAccessor {
	@Accessor("equipment")
	EntityEquipment mite$getEquipment();
}
