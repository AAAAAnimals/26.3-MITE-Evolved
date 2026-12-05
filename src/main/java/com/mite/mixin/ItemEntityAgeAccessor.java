package com.mite.mixin;

import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** canonical {@code ss.a = -18000}：把物品实体年龄置负以暂停消失计时（26.3 无对应 setter）。 */
@Mixin(ItemEntity.class)
public interface ItemEntityAgeAccessor {

	@Accessor("age")
	void mite$setAge(int age);
}