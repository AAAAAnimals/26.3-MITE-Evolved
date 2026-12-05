package com.mite.content;

/**
 * R196 {@code nn} 的实体出生点（{@code spawn_x/y/z}，{@code nn:81}；NBT {@code nn:1808/1858}；
 * 置点 {@code abw:1956-1958} 加入世界时 = 脚底方块坐标）——工单 #37/#28 的 AI 依赖
 * （{@code findPathTowardXYZ(spawn)}、{@code EntityAIWanderBackToSpawnPoint}）。
 */
public interface MiteSpawnPoint {
	int mite$spawnX();

	int mite$spawnY();

	int mite$spawnZ();

	void mite$setSpawnPoint(int x, int y, int z);
}
