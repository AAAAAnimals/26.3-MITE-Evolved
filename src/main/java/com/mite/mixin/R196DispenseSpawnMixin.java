package com.mite.mixin;

import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 默认发射行为 {@code bh.java:29-42}（{@code dispense} 的静态装填部分）与授予 {@code bh:21-27}。
 *
 * <p>canonical：</p>
 * <ul>
 *   <li>{@code :24} 先 {@code par2ItemStack.a(1)} 拆出 1 个；</li>
 *   <li>{@code :33} 物品实体出生点 = 发射口 {@code (x, y - 0.3, z)} —— **不区分朝向**（现代按
 *       {@code direction.getAxis() == Y ? -0.125 : -0.15625} 分档）；</li>
 *   <li>{@code :34-37} {@code pow = nextDouble()*0.1 + 0.2}；速度 {@code (stepX*pow, 0.2, stepZ*pow)}；</li>
 *   <li>{@code :38-40} 三个分量各加 {@code nextGaussian() * 0.0075F * accuracy}（{@code accuracy=6}，
 *       即现代 {@code DEFAULT_ACCURACY}），**3 次 nextGaussian**；现代用 {@code triangle}（每次 2 次
 *       nextDouble）⇒ 随机流与分布都不同。</li>
 * </ul>
 */
@Mixin(DefaultDispenseItemBehavior.class)
public abstract class R196DispenseSpawnMixin {
	@Inject(method = "spawnItem", at = @At("HEAD"), cancellable = true)
	private static void mite$r196SpawnItem(Level level, ItemStack itemStack, int accuracy, Direction direction,
			Position position, CallbackInfo ci) {
		double spawnX = position.x();
		double spawnY = position.y() - 0.3;
		double spawnZ = position.z();
		ItemEntity entity = new ItemEntity(level, spawnX, spawnY, spawnZ, itemStack);
		RandomSource random = level.getRandom();
		double pow = random.nextDouble() * 0.1 + 0.2;
		double motionX = direction.getStepX() * pow;
		double motionY = 0.2F;
		double motionZ = direction.getStepZ() * pow;
		// bh:38-40: widen 0.0075F only after the Gaussian, then multiply by accuracy.
		// Precomputing float spread regroups rounding and changes the exact velocity.
		motionX += random.nextGaussian() * 0.0075F * accuracy;
		motionY += random.nextGaussian() * 0.0075F * accuracy;
		motionZ += random.nextGaussian() * 0.0075F * accuracy;
		entity.setDeltaMovement(motionX, motionY, motionZ);
		level.addFreshEntity(entity);
		ci.cancel();
	}
}
