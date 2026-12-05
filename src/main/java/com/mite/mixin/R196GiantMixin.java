package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.monster.Giant;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.levelgen.Heightmap;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

/**
 * B 裁决：R196 保留**原版 Giant**（{@code nt.java:179} = {@code tk}→"Giant"，巨型僵尸），端口自造的
 * {@code mite:giant} 已删除；R196 的 {@code tk} 数值改由本 mixin 作用于**原版 {@code Giant}**。
 *
 * <ul>
 *   <li>{@code tk:4-6}：{@code N *= 6.0F}（体型倍率）、{@code a(O*6, P*6)}（碰撞箱 ×6）；</li>
 *   <li>{@code tk.az:9-14}：{@code tp.a}(maxHealth) 100、{@code tp.d}(movementSpeed) 0.5、
 *       {@code tp.e}(attackDamage) 50 —— 26.3 原版 {@code Giant.createAttributes} 已完全相同，无需改写；</li>
 *   <li>{@code tk.a(int,int,int):17-19}：{@code world.q(x,y,z) - 0.5F}（{@code abw.q:1635} =
 *       {@code t.h[n(x,y,z)]} 高度图值）→ 寻路代价 = **高度 - 0.5**。</li>
 * </ul>
 *
 * <p>R196 giant collision dimensions are 3.6×10.8; the return injection below restores this from host 3.6×12.0.
 * {@code abw.q} 的高度图类型（顶面/挡光）仍未逐项核对，此处用 {@code MOTION_BLOCKING}；R196 巨人不自然生成。
 */
@Mixin(Giant.class)
public class R196GiantMixin {
	/** R196 {@code tk.a(int,int,int):17-19}。 */
	@ModifyReturnValue(method = "getWalkTargetValue", at = @At("RETURN"))
	private float mite$r196GiantWalkTarget(float original, BlockPos pos, LevelReader level) {
		return level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) - 0.5F;
	}
}
