package com.mite.mixin;

import com.mite.content.MiteEndEntryState;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** ael's provider lifetime maps to ServerLevel; the flag is not persisted. */
@Mixin(ServerLevel.class)
public abstract class MiteEndEntryStateMixin implements MiteEndEntryState {
	@Unique private boolean mite$healEnderDragon;

	@Override public void mite$requestDragonHeal() {
		mite$healEnderDragon = true;
	}

	@Override public boolean mite$consumeDragonHeal() {
		boolean pending = mite$healEnderDragon;
		mite$healEnderDragon = false;
		return pending;
	}
}
