package com.mite.mixin;

import com.mite.content.MiteChestComposting;
import com.mite.content.MiteCompostStore;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;

/**
 * R196 箱子方块**随机刻**驱动（{@code ank.updateTick:174-186}）：
 *
 * <pre>
 * public boolean updateTick(world,x,y,z,rand) {
 *    if (super.updateTick(...) &amp;&amp; world.getBlock(x,y,z) != this) return true;
 *    ary chest_entity = (ary)world.r(x,y,z);
 *    if (chest_entity != null) chest_entity.checkForWormComposting();
 *    return false;
 * }
 * </pre>
 *
 * <p>R196 箱子方块在构造期 {@code this.b(true)}（{@code ank:12} = {@code setTickRandomly(true)}），
 * 故由随机刻调用 {@code updateTick}。现代 {@code ChestBlock} 不随机刻（{@code BlockBehaviour.isRandomlyTicking}
 * 为 {@code properties.isRandomlyTicking}）→ 本 mixin 覆盖 {@code isRandomlyTicking} 返回 {@code true}，
 * 并覆盖 {@code randomTick} 调用 {@code MiteChestComposting}（现代随机刻速率即 {@code randomTickSpeed} 默认 3，
 * 与 1.6.4 每区块段 3 次一致）。
 *
 * <p>作用对象为方块自身的箱子 TE（双箱各半独立，同 R196）。随机源用随机刻传入的 {@code RandomSource}
 * （{@code ServerLevel.random}，对应 R196 {@code world.s}）。
 *
 * <p>方法为对 {@code BlockBehaviour} 继承方法的**软覆盖**（同签名并入 {@code ChestBlock}）；仅影响箱子族。
 */
@Mixin(ChestBlock.class)
public abstract class ChestBlockCompostMixin {
	/** 覆盖 {@code BlockBehaviour.isRandomlyTicking}：箱子恒可随机刻（R196 {@code ank:12 setTickRandomly(true)}）。 */
	protected boolean isRandomlyTicking(BlockState state) {
		return true;
	}

	/** 覆盖 {@code BlockBehaviour.randomTick}：调用 R196 箱子蠕虫堆肥。 */
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		BlockEntity blockEntity = level.getBlockEntity(pos);
		if (blockEntity instanceof ChestBlockEntity chest) {
			MiteChestComposting.process((MiteCompostStore) chest,
					((ChestBlockEntityItemsInvoker) chest).mite$rawItems(), random);
		}
	}
}
