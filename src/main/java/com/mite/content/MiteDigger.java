package com.mite.content;

import net.minecraft.core.BlockPos;

/**
 * R196 {@code EntityAnimalWatcher} 子类的标记接口（僵尸族 tw / EntityGhoul / EntityEarthElemental；尸妖除外）。
 * AI-U11/AI-M05（2026-11-11）：挖掘状态移入 {@link MiteAnimalWatcher}，由 goal {@link MiteWatchAnimalGoal}@1 驱动。
 */
public interface MiteDigger {
	/** 本实体的 watcher 状态；非 watcher（尸妖）返回 {@code null}。 */
	MiteAnimalWatcher mite$watcher();

	/** 当前正在破坏的方块坐标；未挖掘时返回 {@code null}。 */
	default BlockPos mite$getDigTarget() {
		MiteAnimalWatcher w = this.mite$watcher();
		return w == null ? null : w.digTarget();
	}

	/** canonical {@code EntityAnimalWatcher.setBlockToDig(x,y,z,checkClipping)}（qa:145）。 */
	default boolean mite$startDigging(int x, int y, int z, boolean checkClipping) {
		MiteAnimalWatcher w = this.mite$watcher();
		return w != null && w.setBlockToDig(x, y, z, checkClipping);
	}

	/** canonical {@code EntityAnimalWatcher.isDiggingEnabled():20-22}（僵尸 = tw.java:389-395）。 */
	boolean mite$isDiggingEnabled();
}
