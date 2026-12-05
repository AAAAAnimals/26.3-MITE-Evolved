package com.mite.mixin;

import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** R196 ss.d: acid/pepsin and ordinary damage share the persisted Health budget. */
@Mixin(ItemEntity.class)
public interface ItemEntityHealthAccessor {
	@Accessor("health")
	int mite$getHealth();

	@Accessor("health")
	void mite$setHealth(int health);
}
