package com.mite.mixin;

import com.mite.content.MiteR196ProjectileBlockCallbacks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 投射物命中方块后补 R196 的 {@code aqz.a(world,x,y,z,entity)} 回调。
 *
 * <p>canonical 触发点：{@code uq}（投射物基类）/ {@code uh}（箭矢）在碰撞解析里调用
 * {@code world.a(x, y, z, this)}。26.3 对应收敛点 = {@code Projectile.onHitBlock:370-373}
 * （先 {@code state.onProjectileHit(...)}，再 {@code GameEvent.PROJECTILE_LAND}），
 * 故在 {@code TAIL} 追加，现代行为保持原样。
 */
@Mixin(Projectile.class)
public abstract class R196ProjectileBlockCallbackMixin {
	@Inject(method = "onHitBlock", at = @At("TAIL"))
	private void mite$r196BlockProjectileCallback(BlockHitResult hitResult, CallbackInfo ci) {
		Projectile self = (Projectile) (Object) this;
		Level level = self.level();
		BlockPos pos = hitResult.getBlockPos();
		BlockState state = level.getBlockState(pos);

		MiteR196ProjectileBlockCallbacks.onProjectileHit(level, pos, state, self);
	}
}
