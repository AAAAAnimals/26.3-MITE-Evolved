package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteFallingCrush;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 工单 #7：R196 下落实体挤开/砸毁落点方块（{@code sr:59-77}）。
 *
 * <p>挂在现代 {@code FallingBlockEntity.tick} 落点分支的 {@code currentState.canBeReplaced(ctx)} 调用：
 * 原为 {@code false} 且落点方块可被挤开/砸毁时，执行 {@link MiteFallingCrush#dislodgeOrCrush} 并改返回 {@code true}
 * （等价 R196 移除该方块后交由放置分支）。
 */
@Mixin(FallingBlockEntity.class)
public abstract class R196FallingCrushMixin {
	/** A-331 BlockFalling:53 + sr:30: spawn centre (y+0.5F) with N=0.49F ⇒ bottom y+0.5F-0.49F. */
	@org.spongepowered.asm.mixin.injection.ModifyArg(method = "fall", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/item/FallingBlockEntity;<init>(Lnet/minecraft/world/level/Level;DDDLnet/minecraft/world/level/block/state/BlockState;)V"),
			index = 2)
	private static double mite$r196SpawnY(double y) {
		return (double) ((float) y + 0.5F) - (double) (0.98F / 2.0F);
	}

	/** sr.b(float):195-209 has damage but no probabilistic anvil wear or RNG. */
	@WrapOperation(method = "causeFallDamage", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/tags/TagKey;)Z"))
	private boolean mite$r196NoFallingAnvilWear(BlockState state,
			net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> tag, Operation<Boolean> original) {
		if (tag == net.minecraft.tags.BlockTags.ANVIL && state.getBlock() instanceof com.mite.content.MiteAnvilBlock) {
			return false;
		}
		return original.call(state, tag);
	}

	/** A-331 / sr:115: post-move same-space check before any landing/glass decision, including airborne ticks. */
	@Inject(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/item/FallingBlockEntity;onGround()Z", ordinal = 0))
	private void mite$r196PostMoveSameSpace(CallbackInfo ci) {
		MiteFallingCrush.checkForBlockOccupyingSameSpace((FallingBlockEntity) (Object) this);
	}

	@WrapOperation(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/block/state/BlockState;canBeReplaced(Lnet/minecraft/world/item/context/BlockPlaceContext;)Z"))
	private boolean mite$r196DislodgeOrCrush(BlockState occupying, BlockPlaceContext context,
			Operation<Boolean> original) {
		if (original.call(occupying, context)) {
			return true;
		}

		FallingBlockEntity self = (FallingBlockEntity) (Object) this;
		BlockPos pos = context.getClickedPos();
		return MiteFallingCrush.dislodgeOrCrush(self, pos, occupying, context);
	}

	/**
	 * R196 {@code sr:116-117}：落地（{@code this.F}）且**正下方**为玻璃材质（{@code akc.s}）时
	 * {@code destroyBlock(setCollidedWith(this), true)} 破坏之，并**跳过该 tick 的 else-if 分支**
	 * （即本 tick 不放置自身、不掉落物品）。现代对应：在落地分支的 {@code canBeReplaced} 调用**之前**
	 * 破坏下方玻璃并取消本 tick，使下落实体保留、下一 tick 再落一格（与 R196 同序）。
	 *
	 * <p><b>处理器参数只用 {@code CallbackInfo}</b>（不捕获 {@code BlockPlaceContext}）：26.3 的
	 * {@code tick} 在 {@code canBeReplaced} 调用处**就地**构造 {@code new DirectionalPlaceContext(...)}，
	 * 该上下文不是局部变量 ⇒ 若把 {@code BlockPlaceContext} 写成处理器参数，Mixin 在类转换期会抛
	 * {@code InvalidInjectionException: Expected (CallbackInfo;)V but found (BlockPlaceContext;CallbackInfo;)V}
	 * （曾致客户端启动崩溃）。落点坐标改由 {@code self.blockPosition()} 取——与
	 * {@code DirectionalPlaceContext(...).getClickedPos()} 同值（现代 tick 先 `pos = this.blockPosition()` 再就地构造上下文）。
	 *
	 * <p>A-331已在首个onGround判断前执行同位检查，故不再把同位移除推迟到玻璃之后。
	 * 仍为PARTIAL：本玻璃注入取消tick会跳过宿主末尾drag/precise-position；一般掉落的canonical
	 * chance/world-RNG链也未全部移植。不得以此逐tick接线宣称整项忠实通过。
	 */
	@Inject(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/block/state/BlockState;canBeReplaced(Lnet/minecraft/world/item/context/BlockPlaceContext;)Z"),
			cancellable = true)
	private void mite$r196ShatterGlassBelow(CallbackInfo ci) {
		FallingBlockEntity self = (FallingBlockEntity) (Object) this;

		if (!(self.level() instanceof ServerLevel level)) {
			return;
		}

		BlockPos below = self.blockPosition().below();

		if (MiteFallingCrush.isGlassMaterial(level.getBlockState(below))) {
			level.destroyBlock(below, true, self);
			// A-331 sr:91-94,116-117: glass branch keeps the pre-landing 0.98 drag only; undo the host
			// multiply(0.7,-0.5,0.7) already applied above and re-apply the skipped tail air drag/precise flag.
			net.minecraft.world.phys.Vec3 v = self.getDeltaMovement();
			self.setDeltaMovement(v.x / 0.7, v.y / -0.5, v.z / 0.7);
			self.setDeltaMovement(self.getDeltaMovement().scale(0.98F));
			ci.cancel();
		}
	}
}
