package com.mite.mixin;

import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.pathfinder.PathFinder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** abw.a(entity,xyz,range,flags) calls a pathfinder directly, without rf.canUpdatePath. */
@Mixin(PathNavigation.class)
public interface R196WorldPathFinderAccessor {
	@Accessor("pathFinder") PathFinder mite$r196WorldPathFinder();
}
