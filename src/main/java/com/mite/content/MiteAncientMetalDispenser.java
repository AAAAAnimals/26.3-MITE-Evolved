package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;

/**
 * S1-066：R196 金属桶发射器行为（canonical {@code wr.getDispenserBehavior:373-377} → {@code gt}/{@code gs}）。
 *
 * <ul>
 *   <li>{@code gt}（空桶）：朝水/岩浆 → 装成**同材质**满桶（{@code world.s.nextFloat() < getChanceOfMeltingWhenFilledWithLava()}
 *       时岩浆熔毁：{@code blockFX(item_consumed_by_lava)} + 消耗 1 不产桶）；非液体走默认抛出。</li>
 *   <li>{@code gs}（水/岩浆桶）：{@code tryPlaceContainedLiquid(world, null, x,y,z, false)}
 *       （{@code player=null}、{@code allow_source=false}）；成功 → 换空桶，否则默认抛出。</li>
 * </ul>
 *
 * <p>桶内容物仍为本材质 peer（不回退默认桶），经 {@code consumeWithRemainder} 复用原版发射器入库/抛出语义。
 *
 * <p><b>铁族例外（登记，非缺口冒称）</b>：canonical 铁桶（{@code yc:66-68}）为空/水/岩浆 {@code wr}，理应有 {@code gt}/{@code gs}；
 * 但端口**尚未替换原版桶的 ItemVessel 语义**（见 C4 报备 §7①）⇒ 本类**不为原版物品注册**发射器行为，避免覆盖原版
 * {@code BucketItem} 的发射器语义造成半忠实混态。
 */
public final class MiteAncientMetalDispenser {
	private MiteAncientMetalDispenser() {
	}

	/**
	 * 覆盖率缺口登记（{@code metal:content}）：物品未注册时**不**调用 {@code registerBehavior}（禁止以 null 触发 NPE），
	 * 改为登记在此并在 {@code register()} 末尾打印，**不静默吞掉**。正常应为空。
	 */
	private static final java.util.List<String> MISSING = new java.util.ArrayList<>();

	public static java.util.List<String> missingCoverage() {
		return java.util.List.copyOf(MISSING);
	}

	public static void register() {
		for (MiteBucketMetal metal : MiteBucketMetal.values()) {
			if (metal == MiteBucketMetal.IRON) {
				// J2-10: gt:1-48 also applies to iron (melt chance 0.01*mithril/iron); full iron buckets keep host place (= gs).
				registerIfPresent(metal, MiteAncientMetalBucket.Content.EMPTY, new FillBehavior(metal));
				registerIfPresent(metal, MiteAncientMetalBucket.Content.WATER, new PlaceBehavior());
				registerIfPresent(metal, MiteAncientMetalBucket.Content.LAVA, new PlaceBehavior());
				continue;
			}
			// canonical gt:1-48 空桶装液 / gs:1-27 满桶放置，作用于**全部**非铁金属（含古金属）。
			registerIfPresent(metal, MiteAncientMetalBucket.Content.EMPTY, new FillBehavior(metal));
			registerIfPresent(metal, MiteAncientMetalBucket.Content.WATER, new PlaceBehavior());
			registerIfPresent(metal, MiteAncientMetalBucket.Content.LAVA, new PlaceBehavior());
		}
		if (!MISSING.isEmpty()) {
			com.mite.MiteMod.LOGGER.debug("[mite] C4 dispenser coverage gap (no registered item; behavior skipped): {}", MISSING);
		}
		// A-383: yc:1735-1736 / wo / gq:2-24 leave glass bottles on any's default bh (split one and eject).
		DispenserBlock.registerBehavior(net.minecraft.world.item.Items.GLASS_BOTTLE, new DefaultDispenseItemBehavior());
	}

	/** 仅当 {@code itemFor} 非 null 才注册；否则登记缺口。 */
	private static void registerIfPresent(MiteBucketMetal metal, MiteAncientMetalBucket.Content content,
			DispenseItemBehavior behavior) {
		Item item = MiteMetalBuckets.itemFor(metal, content);
		if (item == null) {
			MISSING.add(metal.name() + ":" + content.name());
			return;
		}
		DispenserBlock.registerBehavior(item, behavior);
	}

	/** canonical {@code gt:1-48}：空桶装液。 */
	private static final class FillBehavior extends DefaultDispenseItemBehavior {
		private final MiteBucketMetal metal;

		FillBehavior(MiteBucketMetal metal) {
			this.metal = metal;
		}

		private boolean mite$suppressAnimation;

		@Override
		protected ItemStack execute(BlockSource source, ItemStack dispensed) {
			this.mite$suppressAnimation = false;
			ServerLevel level = source.level();
			Direction dir = source.state().getValue(DispenserBlock.FACING);
			BlockPos target = source.pos().relative(dir);
			MiteAncientMetalBucket.Content got = MiteAncientMetalBucket.liquidContentAt(level, target);
			if (got != MiteAncientMetalBucket.Content.WATER && got != MiteAncientMetalBucket.Content.LAVA) {
				return super.execute(source, dispensed); // canonical：非水/岩浆 → super.b（默认抛出空桶）
			}
			// canonical gt:34-42：岩浆装液先消费世界 Random，命中熔毁（无产物）。
			if (got == MiteAncientMetalBucket.Content.LAVA
					&& level.getRandom().nextFloat() < this.metal.meltChance()) {
				MiteAncientMetalBucket.itemConsumedByLavaFX(level, target); // blockFX(item_consumed_by_lava)（bcw:1747-1754）
				dispensed.shrink(1);
				this.mite$suppressAnimation = true;
				return dispensed;
			}
			// canonical gt:44：移除液源，换成对应满桶（convertOneOfHeldItem 语义）。
			level.setBlock(target, Blocks.AIR.defaultBlockState(), 3);
			this.mite$suppressAnimation = true;
			return this.consumeWithRemainder(source, dispensed,
					new ItemStack(MiteMetalBuckets.itemFor(this.metal, got)));
		}

		@Override
		protected void playAnimation(BlockSource source, Direction direction) {
			if (this.mite$suppressAnimation) {
				this.mite$suppressAnimation = false;
				return;
			}
			super.playAnimation(source, direction);
		}
	}

	/** canonical {@code gs:1-27}：满桶放置（{@code player=null}、非源液）。 */
	private static final class PlaceBehavior extends DefaultDispenseItemBehavior {
		private boolean mite$suppressAnimation;

		@Override
		protected ItemStack execute(BlockSource source, ItemStack dispensed) {
			this.mite$suppressAnimation = false;
			ServerLevel level = source.level();
			Direction dir = source.state().getValue(DispenserBlock.FACING);
			BlockPos target = source.pos().relative(dir);
			MiteBucketMetal metal = MiteAncientMetalBucket.metalOf(dispensed.getItem());
			MiteAncientMetalBucket.Content content = MiteAncientMetalBucket.contentOf(dispensed.getItem());
			if (metal == null || content != MiteAncientMetalBucket.Content.WATER && content != MiteAncientMetalBucket.Content.LAVA) {
				return super.execute(source, dispensed);
			}
			// canonical gs:10：tryPlaceContainedLiquid(world, null, x,y,z, false)。
			boolean placed = dispensed.getItem() instanceof MiteAncientMetalBucket bucket
					? bucket.tryPlaceContainedLiquid(level, null, target, false)
					: MiteAncientMetalBucket.placeIronBucketLiquid(level, null, target, content);
			if (placed) {
				this.mite$suppressAnimation = true;
				return this.consumeWithRemainder(source, dispensed,
						new ItemStack(MiteMetalBuckets.itemFor(metal, MiteAncientMetalBucket.Content.EMPTY)));
			}
			return super.execute(source, dispensed);
		}

		@Override
		protected void playAnimation(BlockSource source, Direction direction) {
			if (this.mite$suppressAnimation) {
				this.mite$suppressAnimation = false;
				return;
			}
			super.playAnimation(source, direction);
		}
	}
}
