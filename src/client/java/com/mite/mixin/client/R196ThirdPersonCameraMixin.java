package com.mite.mixin.client;

import com.mite.content.MiteRaycast;
import com.mite.content.MiteRaycastCollision;
import com.mite.content.MiteRaycastPolicies;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.client.Camera;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * R196 {@code bfe:365-375}：第三人称相机对 {@code RaycastPolicies.for_third_person_view} 逐采样取最近方块碰撞
 * （8 次，`from = pos + (±0.1,±0.1,±0.1)`；`to = from + forwards*(-cameraDist)`）。
 *
 * <p>现代落点（javap 实证）＝ {@code net.minecraft.client.Camera.getMaxZoom(float):301-320} 内的
 * {@code invokevirtual Lnet/minecraft/world/level/Level;clip:(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/HitResult;}
 * （owner = **`Level`**；该调用**接收者是 `this.level`，非 `this`** ⇒ {@code @WrapOperation} 首参 = `Level`）。改用
 * {@link MiteRaycast#performVsBlocks} + {@link MiteRaycastPolicies#FOR_THIRD_PERSON_VIEW}（端口既有），再包成现代 {@link HitResult}。
 *
 * <p><b>登记（近似）</b>：R196 返回 {@code RaycastCollision}，这里以 {@code positionHit/faceHit/blockHit} 构造
 * {@code BlockHitResult}；无命中返回 {@code MISS}。{@code require} 默认（默认 1）——若目标不匹配会**显式失败**（不静默）。
 */
@Mixin(Camera.class)
public abstract class R196ThirdPersonCameraMixin {
	@WrapOperation(method = "getMaxZoom", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/Level;clip(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"))
	private BlockHitResult mite$r196ThirdPersonClip(Level level, ClipContext context, Operation<BlockHitResult> original) {
		MiteRaycastCollision collision = MiteRaycast.performVsBlocks(level, context.getFrom(), context.getTo(),
				MiteRaycastPolicies.FOR_THIRD_PERSON_VIEW, null);

		if (collision == null || collision.blockHit() == null || collision.positionHit() == null) {
			return BlockHitResult.miss(context.getTo(), Direction.DOWN, BlockPos.containing(context.getTo()));
		}

		return new BlockHitResult(collision.positionHit(), collision.faceHit(), collision.blockHit(), false);
	}
}
