package com.mite.content;

import net.minecraft.core.BlockPos;

/**
 * R196 原版 Blaze（{@code td}）在端口侧的载体状态——由 {@code R196BlazeMixin} 在**原版
 * {@code Blaze}** 上实现（B 裁决：R196 堡垒刷怪笼写的是 {@code "Blaze"}，即原版 Blaze，
 * 见 {@code ahb.java:62}；{@code nt.java:187} 亦为 {@code td}→"Blaze"）。
 *
 * <ul>
 *   <li>{@code og:31,336-345,397-405,1499-1505}：{@code came_from_spawner} /
 *       {@code came_from_spawn_block} + 刷怪块坐标；</li>
 *   <li>{@code td.bT/a(boolean):158-170}：蓄力（charged）状态，供 {@code td.af:142-145}
 *       （{@code isOnFire} 返回蓄力态）与渲染使用。</li>
 * </ul>
 */
public interface MiteBlazeState {
	void mite$markSpawnerSpawn(BlockPos pos);

	boolean mite$cameFromSpawner();

	boolean mite$cameFromSpawnBlock();

	boolean mite$isCharged();

	void mite$setCharged(boolean charged);
}
