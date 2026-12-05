package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteBlockDropState;
import com.mite.content.MiteCropHarvest;
import com.mite.content.MiteCropState;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 方块掉落落点（R196 {@code BlockBreakInfo.drop_bounds}）。
 *
 * <p>canonical {@code BlockBreakInfo.java:45-48}：{@code drop_bounds} 默认取
 * {@code (0,0,0)-(1,1,1).scale(0.5)}；构造时若方块有碰撞外形则取
 * {@code block.c_(world,x,y,z).translate(-x,-y,-z).scale(0.5)}。{@code asx.scale:309-319}
 * 是**以中心为轴**缩放各坐标，故整方块得到 0.25..0.75、半砖（0..0.5）得到 0.125..0.375。
 *
 * <p>{@code BlockBreakInfo.java:347-353 createEntityItem}：三个分量各
 * {@code pos + random.nextFloat() * (max - min) + min} —— 消耗世界随机流 3 次 {@code nextFloat()}，
 * 且**不减实体半高**。
 *
 * <p>现代 {@code Block.popResource(Level,BlockPos,ItemStack)}（reference/mc-26.3-src/
 * net/minecraft/world/level/block/Block.java）固定 {@code 0.5 ± 0.25}、用 {@code Mth.nextDouble}
 * 且 y 减去 {@code EntityTypes.ITEM.getHeight()/2}。本注入整体替换为 R196 语义。
 */
@Mixin(Block.class)
public abstract class R196BlockDropPosMixin {
	@Inject(method = "popResource(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/item/ItemStack;)V",
			at = @At("HEAD"), cancellable = true)
	private static void mite$r196DropBounds(Level level, BlockPos pos, ItemStack stack, CallbackInfo ci) {
		if (stack.isEmpty()) {
			ci.cancel();
			return;
		}

		MiteBlockDropState context = mite$dropState.get();
		mite$spawnDrop(level, pos, stack, context != null && context.level() == level && context.pos().equals(pos)
				? context.state() : level.getBlockState(pos));
		ci.cancel();
	}

	@org.spongepowered.asm.mixin.Unique
	private static final ThreadLocal<MiteBlockDropState> mite$dropState = new ThreadLocal<>();


	// R196 BlockBreakInfo:37-47 retains the broken state even after removal.
	@com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V")
	private static void mite$dropSimple(net.minecraft.world.level.block.state.BlockState state, Level level, BlockPos pos,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
		mite$withState(state, level, pos, () -> original.call(state, level, pos));
	}

	@com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;)V")
	private static void mite$dropContainer(net.minecraft.world.level.block.state.BlockState state,
			net.minecraft.world.level.LevelAccessor level, BlockPos pos, net.minecraft.world.level.block.entity.BlockEntity blockEntity,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
		mite$withState(state, level, pos, () -> original.call(state, level, pos, blockEntity));
	}

	@com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)V")
	private static void mite$dropPlayer(net.minecraft.world.level.block.state.BlockState state, Level level, BlockPos pos,
			net.minecraft.world.level.block.entity.BlockEntity blockEntity, net.minecraft.world.entity.Entity breaker, ItemStack tool,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
		mite$withState(state, level, pos, () -> original.call(state, level, pos, blockEntity, breaker, tool));
	}

	// Interleave world RNG rolls and real spawns. Loot queries still return lists.
	@WrapOperation(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemInstance;)Ljava/util/List;"))
	private static List<ItemStack> mite$r196MatureCropUnits(BlockState state, ServerLevel level, BlockPos pos,
			BlockEntity blockEntity, Entity breaker, ItemInstance tool, Operation<List<ItemStack>> original) {
		if (state.is(net.minecraft.world.level.block.Blocks.SNOW)) {
			if (breaker instanceof Player && !com.mite.content.MiteExplosionDropContext.wasExploded()) {
				int depth = state.getValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS);
				boolean silk = com.mite.content.MiteEnchantments.canSilkHarvestBlock(state, tool);
				// arf:115-125,180-185; aqz:1302-1322 rolls and spawns each unit in order.
				for (int i = 0; i < (silk ? 1 : depth); i++) {
					if (level.getRandom().nextFloat() < 1.0F) {
						ItemStack drop = new ItemStack(silk ? net.minecraft.world.item.Items.SNOW : net.minecraft.world.item.Items.SNOWBALL);
						if (silk && depth == 4) {
							drop.set(net.minecraft.core.component.DataComponents.BLOCK_STATE,
									net.minecraft.world.item.component.BlockItemStateProperties.EMPTY.with(
											net.minecraft.world.level.block.SnowLayerBlock.LAYERS, depth));
						}
						Block.popResource(level, pos, drop);
					}
				}
			}
			return List.of();
		}
		if ((state.is(net.minecraft.world.level.block.Blocks.SNOW_BLOCK) || state.is(net.minecraft.world.level.block.Blocks.COAL_BLOCK))
				&& breaker instanceof Player && !com.mite.content.MiteExplosionDropContext.wasExploded()) {
			boolean snow = state.is(net.minecraft.world.level.block.Blocks.SNOW_BLOCK);
			boolean silk = com.mite.content.MiteEnchantments.canSilkHarvestBlock(state, tool);
			// jw:158-163 dispatches eligible silk separately; aqm:29-32 and aqz:1217-1219 are normal drops.
			int count = silk ? 1 : snow ? 8 : 9;
			for (int i = 0; i < count; i++) {
				if (level.getRandom().nextFloat() < 1.0F) {
					Block.popResource(level, pos, silk ? new ItemStack(state.getBlock()) : new ItemStack(
							snow ? net.minecraft.world.item.Items.SNOWBALL : net.minecraft.world.item.Items.COAL));
				}
			}
			return List.of();
		}
		if (com.mite.content.MiteSilverfishHost.isHost(state)) {
			if (breaker instanceof Player player && !com.mite.content.MiteExplosionDropContext.wasExploded()
					&& level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.BLOCK_DROPS)) {
				var host = com.mite.content.MiteSilverfishHost.metadataOf(state);
				// aqs:40-59,122-127; jw:158-163: eligible silk drops the host instead of spawning a mob.
				if (com.mite.content.MiteEnchantments.canSilkHarvestBlock(state, tool)) {
					if (level.getRandom().nextFloat() < 1.0F) {
						Block.popResource(level, pos, new ItemStack(com.mite.content.MiteSilverfishHost.revertedFor(host)));
					}
				} else {
					com.mite.content.MiteSilverfishHost.spawnAfterBreak(level, pos, host, player);
				}
			}
			return List.of();
		}
		if (state.is(net.minecraft.world.level.block.Blocks.VINE)) {
			if (breaker instanceof net.minecraft.world.entity.LivingEntity
					&& !com.mite.content.MiteExplosionDropContext.wasExploded()
					&& com.mite.content.MiteVineHarvest.canSilkHarvest(state, tool)) {
				com.mite.content.MiteVineHarvest.spawnUnits(level, pos, state);
			}
			return List.of();
		}
		if (state.is(net.minecraft.world.level.block.Blocks.NETHER_WART) && breaker instanceof Player player
				&& !com.mite.content.MiteExplosionDropContext.wasExploded()) {
			int fortune = com.mite.content.MiteEnchantments.itemLevel(player.getMainHandItem(), "minecraft:fortune");
			com.mite.content.MiteNetherWartHarvest.emit(level.getRandom(), state, fortune,
					stack -> Block.popResource(level, pos, stack));
			return List.of();
		}
		if (!(breaker instanceof Player) || !MiteCropHarvest.supports(state) || MiteCropState.isDead(state)
				|| state.getValue(CropBlock.AGE) < 7 || MiteCropHarvest.isBlighted(level, pos, state)) {
			return original.call(state, level, pos, blockEntity, breaker, tool);
		}
		MiteCropHarvest.emitMature(level, state, tool, stack -> Block.popResource(level, pos, stack));
		return List.of();
	}

	@org.spongepowered.asm.mixin.Unique
	private static void mite$withState(net.minecraft.world.level.block.state.BlockState state, Object level, BlockPos pos, Runnable action) {
		MiteBlockDropState previous = mite$dropState.get();
		mite$dropState.set(new com.mite.content.MiteBlockDropState(level, pos.immutable(), state));
		try {
			action.run();
		} finally {
			if (previous == null) mite$dropState.remove();
			else mite$dropState.set(previous);
		}
	}

	@org.spongepowered.asm.mixin.gen.Invoker("popResource")
	private static void mite$popResourceFactory(Level level, java.util.function.Supplier<ItemEntity> factory, ItemStack stack) {
		throw new AssertionError();
	}

	@org.spongepowered.asm.mixin.Unique
	private static void mite$spawnDrop(Level level, BlockPos pos, ItemStack stack,
			net.minecraft.world.level.block.state.BlockState state) {
		if (stack.isEmpty() || !(level instanceof ServerLevel serverLevel)
				|| !serverLevel.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.BLOCK_DROPS)) return;
		VoxelShape shape = state.getCollisionShape(level, pos);
		AABB box = shape.isEmpty() ? new AABB(0.0, 0.0, 0.0, 1.0, 1.0, 1.0) : shape.bounds();

		// Modern VoxelShape bounds are already block-local; translating again cancels pos.
		AABB scaled = mite$scaleAboutCenter(box, 0.5);

		RandomSource random = level.getRandom();
		double x = pos.getX() + random.nextFloat() * (scaled.maxX - scaled.minX) + scaled.minX;
		double y = pos.getY() + random.nextFloat() * (scaled.maxY - scaled.minY) + scaled.minY;
		double z = pos.getZ() + random.nextFloat() * (scaled.maxZ - scaled.minZ) + scaled.minZ;

		// Reuse the supplier overload: its delay/picked-player and pending-spawn hooks are authoritative.
		mite$popResourceFactory(level, () -> new ItemEntity(level, x, y, z, stack.copy()), stack);

	}

	@org.spongepowered.asm.mixin.Unique
	private static AABB mite$scaleAboutCenter(AABB box, double amount) {
		double centerX = (box.minX + box.maxX) * 0.5;
		double centerY = (box.minY + box.maxY) * 0.5;
		double centerZ = (box.minZ + box.maxZ) * 0.5;

		return new AABB(
				centerX + (box.minX - centerX) * amount,
				centerY + (box.minY - centerY) * amount,
				centerZ + (box.minZ - centerZ) * amount,
				centerX + (box.maxX - centerX) * amount,
				centerY + (box.maxY - centerY) * amount,
				centerZ + (box.maxZ - centerZ) * amount);
	}
}
