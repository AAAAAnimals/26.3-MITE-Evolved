package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.AbstractSkullBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * R196 下落实体挤开/砸毁落点方块（工单 #7）。
 *
 * <p>canonical：
 * <ul>
 *   <li>{@code sr.checkForBlockOccupyingSameSpace:59-77}：落点方块非液体（{@code !cU.d()}）且
 *       {@code canDislodgeOrCrushBlockAt} 为真时——{@code aqz.J.canFallDownTo}(下方) 可继续下落 →
 *       {@code info.setCollidedWith(this)}（**正常掉落自身** + {@code "random.pop"} 音效）；否则
 *       {@code info.setCrushed(falling_block)}（**砸毁、默认零掉落**：{@code aqz.dropBlockAsEntityItem:1179-1181}
 *       {@code if (info.wasCrushed()) return 0;}）→ 随后 {@code world.i(x,y,z)} 移除该方块。</li>
 *   <li>{@code aqz.isDislodgedOrCrushedByFallingBlock:1149} = {@code !isSolid(metadata) || falling.canReplaceBlock(...)}；
 *       {@code sr.canDislodgeOrCrushBlockAt:54-56} 为其静态封装。</li>
 * </ul>
 *
 * <p>端口按「现代 {@code FallingBlockEntity.tick} 落点分支的 {@code currentState.canBeReplaced(ctx)}」挂钩：
 * 原返回 {@code false} 且落点方块可被挤开/砸毁时，执行本逻辑并改返回 {@code true}，使现代随后按自身
 * {@code canSurvive}/{@code isFree} 判定放置下落实体（与 R196 {@code !canFallDownTo → 放置} 一致）。
 *
 * <p><b>登记（近似/未做）</b>：
 * ① {@code isSolid}（R196 全实心）已统一走 {@link MiteBlockSolidity}（B01 底座，替代原现代
 * {@code isCollisionShapeFullBlock} 近似）；{@code canReplaceBlock} 的**铁砧覆写**（{@code amv:163-165}：
 * 材质 {@code akc.q}（circuits）也算可替换）已接，走 {@link MiteFallingPhysics#anvilCanReplace(BlockState)}；
 * 非铁砧下落方块（沙/砾）仍以 {@code canBeReplaced(BlockPlaceContext)} 承载基类
 * {@code existing.canBeReplacedBy(...)}（液体 / alwaysReplaceable / 硬度 0）语义，逐方块差异未建模；
 * ② 「砸毁零掉落」逐方块覆盖：R196 唯一非零覆写 = {@code aqk:94-96} 头骨砸毁 → 1× 骨粉（已接，见
 * {@link #r196CrushedDrop(BlockState)}）；其余（{@code aoj}/{@code aqe}/{@code BlockFlowerPotMulti}）为 0，与默认一致；
 * ③ 掉落 {@code Block.dropResources} 走现代战利品表（≈ R196 默认自掉自身）；
 * ④ A-331已在服务端移动后、首个onGround判断前显式逐tick检查同位方块；不再以blocksBuilding宣称等价；
 * ⑤ R196 落地时若**正下方**为玻璃（{@code akc.s}）会破坏之（{@code sr:116-117}）——**已接**，见
 * {@link #isGlassMaterial(BlockState)} + {@code R196FallingCrushMixin}（落地分支 {@code canBeReplaced}
 * 前判玻璃，破坏并取消本 tick 的放置/丢弃，等价 R196「destroyBlock 后跳过 else-if 分支」）。
 *
 * <p>⑥ R196 {@code sr:64} 的「还能否继续下落」用的是 {@code aqz.J.canFallDownTo}（{@code aqz.J} = 沙方块，
 * {@code BlockFalling:77-81}：{@code !below.isSolid(meta) || sr.canDislodgeOrCrushBlockAt(world, this=sand, ...)}）
 * ⇒ **即使下落方块是铁砧**，这一内层判定也走基类 {@code canReplaceBlock}、不享 circuits 覆写；
 * 二者分工是「外层用下落方块身份判可否挤出/砸碎，内层恒用沙身份判是掉落自身还是砸毁零掉落」。
 * 端口 {@link #canFallDownTo} 按此保持「非实心 || {@code canBeReplaced()}」，未把铁砧覆写带进内层
 * （{@code MiteFallingPhysics.canFallDownTo(Level, BlockPos, BlockState)} 在铁砧时走了
 * {@code anvilCanReplace}，与 {@code sr:64} 的沙身份不同——已作为 CROSS-OWNER 记录，本窗不改该文件）。
 */
public final class MiteFallingCrush {
	private MiteFallingCrush() {
	}

	/** A-331: only observe the actual getDrops return within this exact dropResources invocation. */
	private static final ThreadLocal<DropFeedback> DROP_FEEDBACK = new ThreadLocal<>();

	private static final class DropFeedback {
		final ServerLevel level;
		final BlockPos pos;
		final BlockState state;
		boolean hasDrops;

		DropFeedback(ServerLevel level, BlockPos pos, BlockState state) {
			this.level = level;
			this.pos = pos.immutable();
			this.state = state;
		}
	}

	/** Called after the dedicated wrapper's single original return; never evaluates loot or consumes RNG. */
	public static void observeDrops(BlockState state, ServerLevel level, BlockPos pos,
			java.util.List<ItemStack> drops) {
		DropFeedback frame = DROP_FEEDBACK.get();
		if (frame == null || frame.level != level || frame.state != state || !frame.pos.equals(pos) || drops == null) return;
		for (ItemStack stack : drops) {
			if (stack != null && !stack.isEmpty() && stack.getCount() > 0) {
				frame.hasDrops = true;
				return;
			}
		}
	}

	private static boolean dropResourcesWithFeedback(BlockState state, ServerLevel level, BlockPos pos) {
		DropFeedback previous = DROP_FEEDBACK.get();
		DropFeedback frame = new DropFeedback(level, pos, state);
		DROP_FEEDBACK.set(frame);
		try {
			Block.dropResources(state, level, pos);
			return frame.hasDrops;
		} finally {
			if (previous == null) DROP_FEEDBACK.remove();
			else DROP_FEEDBACK.set(previous);
		}
	}

	/** sr:59-77 / 115: server-side same-space check also runs while the entity is still airborne. */
	public static void checkForBlockOccupyingSameSpace(FallingBlockEntity entity) {
		if (!(entity.level() instanceof ServerLevel level)) return;
		// sr:30 / 103-115 use center v; modern Entity#getY is the bottom (v - N).
		BlockPos pos = BlockPos.containing(entity.getX(), entity.getY() + (double) (entity.getBbHeight() / 2.0F), entity.getZ());
		BlockPlaceContext context = new net.minecraft.world.item.context.DirectionalPlaceContext(
				level, pos, net.minecraft.core.Direction.DOWN, ItemStack.EMPTY, net.minecraft.core.Direction.UP);
		dislodgeOrCrush(entity, pos, level.getBlockState(pos), context);
	}

	/**
	 * R196 {@code aqz.isDislodgedOrCrushedByFallingBlock:1149-1151}：
	 * {@code !this.isSolid(metadata) || falling_block.canReplaceBlock(falling_block_metadata, this, metadata)}。
	 *
	 * <p>第二个析取项由**下落方块的身份**决定（基类 {@code aqz:1545-1552} + 铁砧覆写 {@code amv:163-165}），
	 * 故 {@code falling} 由调用方传入——对应 R196 实体把 {@code aqz.getBlock(this.a)} 交给
	 * {@code sr.canDislodgeOrCrushBlockAt:54-56}。铁砧多一条「材质 = {@code akc.q}（circuits）也可替换」，
	 * 该判据统一由 {@link MiteFallingPhysics#anvilCanReplace(BlockState)} 承担（含基类两档），本类不再自判一遍。
	 */
	public static boolean isDislodgedOrCrushedByFallingBlock(ServerLevel level, BlockPos pos, BlockState occupying,
			BlockPlaceContext context, BlockState falling) {
		if (occupying.getBlock() instanceof net.minecraft.world.level.block.BaseRailBlock) return false; // amy:130-132
		if (!MiteBlockSolidity.isSolid(occupying)) {
			return true;
		}

		return canReplaceBlockFor(falling, occupying, context);
	}

	/** R196 {@code aqz.canReplaceBlock}：铁砧走 {@code amv:163-165} 覆写，其余走基类（现代近似，见类注释 ①）。 */
	private static boolean canReplaceBlockFor(BlockState falling, BlockState existing, BlockPlaceContext context) {
		if (falling.getBlock() instanceof MiteAnvilBlock) {
			return MiteFallingPhysics.anvilCanReplace(existing);
		}

		return existing.canBeReplaced(context);
	}

	/**
	 * R196 {@code akc.s}（玻璃材质）：{@code aqz:20} {@code aol} glass、{@code aqz:102} {@code aqy} glass_pane、
	 * {@code aqz:89} {@code aom} glowstone（**canonical 同材质**，故一并计入）。
	 * 现代尚存 R196 所无的染色玻璃族（16 色 + 对应玻璃板）——同为玻璃材质语义，按 {@code _stained_glass[_pane]}
	 * 命名并入（登记为现代扩展）。
	 */
	public static boolean isGlassMaterial(BlockState state) {
		Block block = state.getBlock();

		// A-332: ana:1-6 constructs the R196 beacon with akc.s (glass), too.
		if (block == Blocks.GLASS || block == Blocks.GLASS_PANE || block == Blocks.GLOWSTONE || block == Blocks.BEACON) {
			return true;
		}

		Identifier id = BuiltInRegistries.BLOCK.getKey(block);

		if (id == null) {
			return false;
		}

		String path = id.getPath();
		return path.endsWith("_stained_glass") || path.endsWith("_stained_glass_pane");
	}

	/** R196 {@code sr.canFallDownTo:77-81}：下方非实心或可挤开/砸毁 → 可继续下落。 */
	static boolean canFallDownTo(ServerLevel level, BlockPos below) {
		BlockState state = level.getBlockState(below);
		return !MiteBlockSolidity.isSolid(state) || state.canBeReplaced();
	}

	/**
	 * R196 {@code sr.checkForBlockOccupyingSameSpace:59-77}。
	 *
	 * @return 是否执行了挤开/砸毁（true 时调用方应视为落点可替换）
	 */
	public static boolean dislodgeOrCrush(FallingBlockEntity entity, BlockPos pos, BlockState occupying,
			BlockPlaceContext context) {
		if (!(entity.level() instanceof ServerLevel level)) {
			return false;
		}

		if (occupying.isAir() || occupying.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock
				|| !isDislodgedOrCrushedByFallingBlock(level, pos, occupying, context, entity.getBlockState())) {
			return false;
		}

		if (canFallDownTo(level, pos.below())) {
			// sr:70-71: only a positive drop result consumes the two entity-random pitch draws.
			// PARTIAL: the underlying host loot/chance world-RNG chain is not a canonical port yet.
			if (dropResourcesWithFeedback(occupying, level, pos)) {
				float pitch = (entity.getRandom().nextFloat() - entity.getRandom().nextFloat()) * 0.7F + 1.0F;
				level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.ITEM_PICKUP,
						SoundSource.BLOCKS, 0.3F, pitch * 2.0F);
			}
		} else {
			// 否则 crushed → 默认零掉落（aqz:1179-1181）；逐方块覆盖见 r196CrushedDrop（aqk:94-96）。
			ItemStack crushedDrop = r196CrushedDrop(occupying);
			if (!crushedDrop.isEmpty()) {
				Block.popResource(level, pos, crushedDrop);
			}
		}

		level.removeBlock(pos, false);
		return true;
	}

	/**
	 * R196「砸毁」逐方块**非零**掉落覆盖（{@code aqz.dropBlockAsEntityItem:1179-1181} 默认 crushed → 0）。
	 *
	 * <p>canonical 全库仅 {@code aqk:94-96}（头骨：{@code BlockMountedWithTileEntity} + TileEntitySkull {@code asn}）
	 * 覆写为非零：{@code if (info.wasCrushed()) return this.dropBlockAsEntityItem(info, new ye(yc.aY, 1, 15));}
	 * ——{@code yc.aY} = {@code dyePowder}(id 95) subtype **15**，R196 lang {@code item.dyePowder.white.name=Bone Meal}
	 * ⇒ 1× 骨粉。其余覆写（{@code aoj:118} / {@code aqe:103} / {@code BlockFlowerPotMulti:83}）均返回 0，与默认一致。
	 *
	 * <p>端口无 R196 单件多子类型的 {@code dyePowder}，其 subtype 15 的忠实现代载体 = {@code minecraft:bone_meal}
	 * （{@code port_to_r196_ids.tsv}：{@code minecraft:bone_meal → id 95}）。头骨含立地/壁挂两态，现代
	 * {@code AbstractSkullBlock} 同时覆盖 {@code SkullBlock}（立地）与 {@code WallSkullBlock}（壁挂）。
	 */
	static ItemStack r196CrushedDrop(BlockState occupying) {
		if (occupying.getBlock() instanceof AbstractSkullBlock) {
			return new ItemStack(Items.BONE_MEAL);
		}

		return ItemStack.EMPTY;
	}
}
