package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * R196 射线单次命中记录（canonical {@code RaycastCollision.java:1-178}）——工单 #40 步骤 ③ 数据模型。
 *
 * <p>canonical 字段：{@code raycast}（所属射线）、{@code world}、{@code object_hit}（方块或实体）、
 * 方块命中 {@code block_hit_x/y/z} + 偏移 {@code block_hit_offset_x/y/z} + {@code block_hit_metadata}、
 * 邻块 {@code neighbor_block_x/y/z}、{@code face_hit}（{@code EnumFace}）、{@code position_hit}（{@code atc}）。
 *
 * <p>端口以不可变 record 表达：{@code entityHit != null} 为实体命中，否则为方块命中（{@code blockHit} 非空）。
 * <b>登记（未做）</b>：构造期的邻块/元数据计算（`RaycastCollision` 两个构造器）与 `Raycast` 的遍历排序未落。
 */
public record MiteRaycastCollision(BlockPos blockHit, float offsetX, float offsetY, float offsetZ, int metadata,
		BlockPos neighbor, Direction faceHit, Vec3 positionHit, Entity entityHit) {

	/** R196 {@code RaycastCollision(raycast, entity_hit, intercept)}。 */
	public static MiteRaycastCollision forEntity(Entity entityHit, Direction faceHit, Vec3 positionHit) {
		return new MiteRaycastCollision(null, 0.0F, 0.0F, 0.0F, 0, null, faceHit, positionHit, entityHit);
	}

	/** R196 {@code RaycastCollision(raycast, x, y, z, face_hit, position_hit)}。 */
	public static MiteRaycastCollision forBlock(BlockPos blockHit, float offsetX, float offsetY, float offsetZ,
			int metadata, BlockPos neighbor, Direction faceHit, Vec3 positionHit) {
		return new MiteRaycastCollision(blockHit, offsetX, offsetY, offsetZ, metadata, neighbor, faceHit, positionHit,
				null);
	}

	public boolean isEntity() {
		return this.entityHit != null;
	}

	/** canonical {@code RaycastCollision.isBlockAt(int x, int y, int z)}。 */
	public boolean isBlockAt(int x, int y, int z) {
		return this.blockHit == null ? false
				: x == this.blockHit.getX() && y == this.blockHit.getY() && z == this.blockHit.getZ();
	}

	/** R196 {@code RaycastCollision} 方块构造器：由 {@code face_hit} 推导邻块（BOTTOM→y-1、TOP→y+1、…）。 */
	public static BlockPos neighborFromFace(BlockPos blockHit, Direction faceHit) {
		return faceHit == null ? null : blockHit.relative(faceHit);
	}

	/** R196 方块构造器便捷式（邻块由 {@code faceHit} 推导）。 */
	public static MiteRaycastCollision forBlock(BlockPos blockHit, float offsetX, float offsetY, float offsetZ,
			int metadata, Direction faceHit, Vec3 positionHit) {
		return forBlock(blockHit, offsetX, offsetY, offsetZ, metadata, neighborFromFace(blockHit, faceHit), faceHit,
				positionHit);
	}

	/**
	 * R196 {@code RaycastCollision.getDistanceFromOriginToCollisionPoint()} =
	 * {@code raycast.getOrigin().d(position_hit)}；{@code atc.d(atc)} 逐式 {@code ls.a(dx²+dy²+dz²)}，
	 * 而 {@code ls.a(double)} = {@code (float)Math.sqrt(par0)} → **先取 float 再拓宽 double**（保留精度语义）。
	 */
	public double distanceFromOriginToCollisionPoint(Vec3 origin) {
		double dx = this.positionHit.x - origin.x;
		double dy = this.positionHit.y - origin.y;
		double dz = this.positionHit.z - origin.z;

		return (double) (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
	}
}
