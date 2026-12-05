package com.mite.content;

import net.minecraft.world.inventory.DataSlot;

/** Access bridge for the inherited AbstractContainerMenu.addDataSlot method. */
public interface MiteDataSlotAdder {
	DataSlot mite$addDataSlot(DataSlot slot);
}
