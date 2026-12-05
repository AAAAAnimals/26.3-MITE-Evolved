package com.mite.content;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** yc.onion / yv.onItemRightClick: edible seed planted on farmland's top face. */
public final class MiteOnionItem extends BlockItem {
	/**
	 * canonical {@code yv:26} 的 {@code instanceof anr || instanceof aqq} 判定域：
	 * {@code anr} 的子类只有 {@code ani}/{@code apt}/{@code BlockCropsDead}/{@code BlockOnion}（canonical 源码机械可查），
	 * {@code aqq} 为 {@code final}。这些类名由 {@code r196_block_props.tsv} 的 {@code class} 列给出。
	 */
	private static final Set<String> GROWING_PLANT_CLASSES =
			Set.of("anr", "aqq", "ani", "apt", "BlockCropsDead", "BlockOnion");

	private static volatile Set<String> clickCancelPortIds;

	public MiteOnionItem(Properties properties) { super(MiteBlocks.ONIONS, properties); }

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!(context.getLevel() instanceof net.minecraft.server.level.ServerLevel serverLevel)
				|| !(context.getPlayer() instanceof net.minecraft.server.level.ServerPlayer serverPlayer)) {
			return InteractionResult.PASS;
		}

		// canonical yv.onItemRightClick:14：服务端选择射线（partial_tick, hit_liquids=false）。
		MiteRaycastCollision rc = MiteRaycast.getSelectedObject(serverLevel, serverPlayer, false, false, null);

		if (rc == null || rc.blockHit() == null) {
			return InteractionResult.PASS;
		}

		// canonical yv:19-21 技能门 = areSkillsEnabled() && !hasSkill(FARMING) ⇒ 不放置。
		// 端口落点 = R196FarmingPlantingGateMixin（@Mixin(BlockItem.class) useOn HEAD），本类只负责 yv:23 的射线/土壤门。
		// canonical yv:23：face_hit.isTop() && 命中方块 == 土壤 && 邻块（顶面）为空。
		BlockState hitState = serverLevel.getBlockState(rc.blockHit());

		if (rc.faceHit() == Direction.UP
				&& hitState.is(Blocks.FARMLAND)
				&& serverLevel.isEmptyBlock(rc.blockHit().above())) {
			BlockHitResult hit = new BlockHitResult(rc.positionHit(), Direction.UP, rc.blockHit(), false);
			return super.useOn(new UseOnContext(serverPlayer, context.getHand(), hit));
		}

		// canonical yv:26-31：命中生长作物（{@code anr} 及其子类 / {@code aqq}）或命中土壤（{@code aof}=farmland）
		// 顶面 ⇒ {@code player.cancelRightClick(); return true;} —— 吃掉这次右键但既不放置也**不进食**。
		// 端口落点必须是 SUCCESS：若返回 PASS，现代会回落到 {@code Item.use()} 把洋葱吃掉（与 canonical 相反）。
		if ((rc.faceHit() == Direction.UP && hitState.is(Blocks.FARMLAND))
				|| clickCancelPortIds().contains(blockId(hitState.getBlock()))) {
			return InteractionResult.SUCCESS;
		}

		// canonical yv:32：其余方块 {@code return false} ⇒ 调用方继续尝试进食 ⇒ PASS 等价。
		return InteractionResult.PASS;
	}

	private static String blockId(Block block) {
		return BuiltInRegistries.BLOCK.getKey(block).toString();
	}

	/**
	 * {@code yv:26} 判定域在本端口的体现：R196 {@code anr}（含子类）/{@code aqq} 类方块所映射的端口方块 id。
	 *
	 * <p>数据同 {@link MiteBlockCarryable}：{@code r196_block_props.tsv} 的 {@code class} 列 + {@code port_to_r196_ids.tsv}
	 * 的 {@code kind=block} 行（多别名共享同一 R196 id 时全部收录）。表缺失 ⇒ 空集（只剩 farmland 分支）。
	 */
	private static Set<String> clickCancelPortIds() {
		Set<String> cached = clickCancelPortIds;

		if (cached != null) {
			return cached;
		}

		Set<String> canonicalIds = new HashSet<>();
		Set<String> result = new HashSet<>();

		try (InputStream in = MiteOnionItem.class.getResourceAsStream("/data/mite/reference/r196_block_props.tsv")) {
			if (in != null) {
				BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
				String line;

				while ((line = reader.readLine()) != null) {
					if (line.isEmpty() || line.charAt(0) == '#') continue;

					String[] cells = line.split("\t", -1);

					if (cells.length < 2) continue;
					if (GROWING_PLANT_CLASSES.contains(cells[1].trim())) canonicalIds.add(cells[0].trim());
				}
			}
		} catch (Exception ignored) {
			// 缺表 ⇒ 空集，不扩大取消域。
		}

		try (InputStream in = MiteOnionItem.class.getResourceAsStream("/data/mite/reference/port_to_r196_ids.tsv")) {
			if (in != null) {
				BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
				String line;

				while ((line = reader.readLine()) != null) {
					if (line.isEmpty() || line.charAt(0) == '#') continue;

					String[] cells = line.split("\t", -1);

					if (cells.length < 3 || !"block".equals(cells[1])) continue;
					if (!canonicalIds.contains(cells[2].trim())) continue;

					result.add(cells[0].trim());
				}
			}
		} catch (Exception ignored) {
			// 同上。
		}

		clickCancelPortIds = result;
		return result;
	}
}
