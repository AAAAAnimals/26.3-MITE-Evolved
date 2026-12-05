package com.mite.mixin;

import com.mite.content.MiteSpawnPoint;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 实体出生点 {@code nn.spawn_x/y/z}（{@code nn:81}；NBT 写 {@code nn:1808-1810}、读 {@code nn:1858-1860}）。
 *
 * <p>置点：{@code abw:1956-1958}（{@code spawnEntityInWorld} 成功时 = 脚底方块坐标），端口见
 * {@link MiteSpawnPointSetMixin}。消费点：{@code EntityAIGetOutOfWater/EntityAIGetOutOfLava/
 * EntityAIWanderBackToSpawnPoint/EntityAIWitchRoaming} 的 {@code findPathTowardXYZ(spawn,…)}。
 *
 * <p><b>登记（适配）</b>：R196 在 {@code nn}（所有实体）上；端口挂 {@link Mob}（AI 消费点均为怪物/动物）。
 */
@Mixin(Mob.class)
public abstract class MiteEntitySpawnPointMixin implements MiteSpawnPoint {
	@Unique
	private int mite$spawnX;
	@Unique
	private int mite$spawnY;
	@Unique
	private int mite$spawnZ;

	@Override
	public int mite$spawnX() {
		return this.mite$spawnX;
	}

	@Override
	public int mite$spawnY() {
		return this.mite$spawnY;
	}

	@Override
	public int mite$spawnZ() {
		return this.mite$spawnZ;
	}

	@Override
	public void mite$setSpawnPoint(int x, int y, int z) {
		this.mite$spawnX = x;
		this.mite$spawnY = y;
		this.mite$spawnZ = z;
	}

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void mite$saveSpawnPoint(ValueOutput output, CallbackInfo ci) {
		output.putInt("spawn_x", this.mite$spawnX);
		output.putInt("spawn_y", this.mite$spawnY);
		output.putInt("spawn_z", this.mite$spawnZ);
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$loadSpawnPoint(ValueInput input, CallbackInfo ci) {
		this.mite$spawnX = input.getIntOr("spawn_x", 0);
		this.mite$spawnY = input.getIntOr("spawn_y", 0);
		this.mite$spawnZ = input.getIntOr("spawn_z", 0);
	}
}
