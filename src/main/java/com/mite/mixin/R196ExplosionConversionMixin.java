package com.mite.mixin;

import com.mite.content.MiteExplosionConversions;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * 工单 #18：R196 爆炸**材质转换**掉落（canonical {@code aqz.dropBlockAsEntityItem:1183-1215} 默认 handler）。
 *
 * <p>挂在 {@code BlockBehaviour.getDrops(BlockState, LootParams.Builder)}——它正是
 * {@code BlockState.getDrops(params)} 的实现（{@code BlockBehaviour$BlockStateBase:782-783} 转发），
 * 且在 {@code onExplosionHit:184} 的掉落求值窗口内（{@code MiteExplosionDropContext} 已置位）。
 * 与既有 {@code StartingPlantDropsMixin}/{@code StemHarvestMixin} 用同一注入点与签名。
 *
 * <p>仅当 {@link MiteExplosionConversions#convert} 给出转换结果时才改返回（木→木棍 / 布→线 / 石→圆石）；
 * 其余（无材质转换、ZERO/FORTY_PERCENT 档、非爆炸）一律放行现代逻辑与既有逐块 {@code mite:was_exploded} 表。
 * 例外：蘑菇方块（{@code aou:68-81}）**任何破坏方式**都按 {@code nextInt(10)-7} 掉小蘑菇且无 silk 自掉，
 * 由 {@link MiteExplosionConversions#plainDrops} 在转换结果为空时接管。
 *
 * <p>本类同时承载 canonical 的四条伴生规则：
 * <ul>
 * <li>{@code aqz:1327-1329} 容器自定义名（{@code info.tile_entity.getCustomInvName()}）——{@link #mite$customName}；</li>
 * <li>{@code aqz:1343-1348} 掉落物经验（{@code getExperienceReward} × 件数）——{@link #mite$awardExperience}；</li>
 * <li>{@code aqz:1360-1394} 生成实体（{@code doTileDrops} 门 / {@code b=10} pickupDelay / 爆炸待生成列表 / 爆风）——{@link #mite$inlineDrop}；</li>
 * <li>经验**单一来源**：R196 只有 {@code aqz:1343-1348} 一处发经验，原版 {@code onExplosionHit:171/183} 的
 * 「玩家引发爆炸给矿石经验」hack 必须抑制——{@link #mite$suppressVanillaExplosionExperience}。</li>
 * </ul>
 */
@Mixin(BlockBehaviour.class)
public class R196ExplosionConversionMixin {
	@Inject(method = "getDrops", at = @At("HEAD"), cancellable = true)
	private void mite$r196ExplosionMaterialConversion(BlockState state, LootParams.Builder params,
			CallbackInfoReturnable<List<ItemStack>> cir) {
		boolean inline = com.mite.content.MiteExplosionDropContext.wasExploded();
		java.util.function.Consumer<ItemStack> onDrop = inline ? mite$inlineDrop(state, params) : ignored -> { };
		// 坐标只为 canonical 的铁砧覆写而传（amv:222-226 的 info.setDamage 需要解引用方块实体）；其余分支忽略。
		var origin = params.getOptionalParameter(LootContextParams.ORIGIN);
		List<ItemStack> converted = MiteExplosionConversions.convert(state, params.getLevel(),
				origin == null ? null : BlockPos.containing(origin),
				params.getLevel().getRandom(), onDrop, mite$customName(params));

		if (converted != null) {
			if (inline) {
				mite$awardExperience(state, params, converted);
			}

			cir.setReturnValue(inline ? List.of() : converted);
			return;
		}

		List<ItemStack> plain = MiteExplosionConversions.plainDrops(state, params.getLevel().getRandom(), onDrop);

		if (plain != null) {
			cir.setReturnValue(inline ? List.of() : plain);
		}
	}

	/**
	 * canonical 的**第二条通道：副作用实体**（掉落之外的「破坏那一刻」行为）。
	 *
	 * <p>R196 里这条通道挂在**各自的覆写上、且都早于掉落**：刷怪笼在自己的
	 * {@code dropBlockAsEntityItem} 开头调 {@code api:15 this.j(info.world, info.x, info.y, info.z,
	 * 15 + info.world.s.nextInt(15) + info.world.s.nextInt(15))} 再 {@code api:16 return 0}；
	 * 蠹虫块在 {@code aqs:123} 条件成立时先 {@code spawnSilverfishEntity} 再 {@code aqs:127 return 0}
	 * （条件在爆炸下恒不成立，见下）。即「先副作用、后（0 件）掉落」。现代宿主把这两件事分在
	 * {@code BlockBehaviour.onExplosionHit} 的不同位置（{@code :183} 的 {@code spawnAfterBreak}、{@code :184} 的
	 * {@code getDrops}），而 R196 的语义是「只要有爆炸破坏就一定先跑生成、再跑掉落」，因此这里挂在
	 * {@code onExplosionHit} 的 **HEAD**：与掉落求值同一次爆炸、同一方块坐标，且不依赖 {@code getDrops}
	 * 是否被别的入口绕过。掉落通道（{@link #mite$r196ExplosionMaterialConversion}）不掺任何 spawn。
	 *
	 * <p>随机消耗见 {@link MiteExplosionSpawns#onBlockDestroyedAt}：刷怪笼经验 **恰好 2 次**
	 * {@code level.getRandom().nextInt(15)}（canonical {@code info.world.s}，同一游标、同一位置）；
	 * 蠹虫块爆炸 **0 次**（canonical 的生成条件需要玩家或蠹虫作为责任者，
	 * {@code BlockBreakInfo.setExploded:128-132} 从不写 responsible 实体 ⇒ 条件恒不成立）。
	 *
	 * <p>注意 {@code dropExperience} 抑制：{@link #mite$suppressVanillaExplosionExperience} 会把
	 * {@code doDropExperienceHack} 置 false，于是 {@code SpawnerBlock.spawnAfterBreak:33-39} 的原版
	 * {@code 15 + nextInt(15) + nextInt(15)} 不会跑；刷怪笼经验由本通道按 canonical 位置补一次（不双发）。
	 */
	@Inject(method = "onExplosionHit", at = @At("HEAD"))
	private void mite$r196ExplosionSpawnSideEffects(BlockState state, net.minecraft.server.level.ServerLevel level,
			BlockPos pos, net.minecraft.world.level.Explosion explosion,
			java.util.function.BiConsumer<ItemStack, BlockPos> onHit, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		if (state == null || state.isAir() || level == null || pos == null) {
			return;
		}

		com.mite.content.MiteExplosionSpawns.onBlockDestroyedAt(level, pos, state,
				state.hasBlockEntity() ? level.getBlockEntity(pos) : null);
	}

	/**
	 * canonical 的**单一经验发放点**：R196 整条爆炸链只有 {@code aqz:1343-1348} 一处发经验
	 * （{@code getExperienceReward × num_drops}，经 {@link MiteExplosionConversions#dropExperience} 分档成球）。
	 *
	 * <p>原版另有「玩家引发的爆炸给矿石经验」的 hack：
	 * {@code BlockBehaviour.onExplosionHit} 把 {@code doDropExperienceHack = explosion.getIndirectSourceEntity() instanceof Player}
	 * 传给 {@code state.spawnAfterBreak}（{@code reference/mc-26.3-src/net/minecraft/world/level/block/state/BlockBehaviour.java:171}
	 * 赋值、{@code :183} 传入），随后由 {@code DropExperienceBlock.spawnAfterBreak}
	 * （{@code reference/mc-26.3-src/net/minecraft/world/level/block/DropExperienceBlock.java:19-24}）与
	 * {@code RedStoneOreBlock.spawnAfterBreak}（同目录 {@code RedStoneOreBlock.java:87-92}）发放 2-5 点原版经验。
	 * R196 **无**此路径（{@code wasExploded()} 分支里从不发原版经验）。
	 *
	 * <p>选择「抑制原版路径」而不是「回退我方经验」：原版给的是 2-5 点且只覆盖矿石子集，与 R196 的
	 * {@code getExperienceReward × 件数}（青金石矿 3-5 件 ×5、红石矿 3-5 件 ×5）数值完全不同，回退只会两头都不忠实。
	 * 抑制范围仅限 {@code MiteExplosionDropContext} 置位窗口（即确实由本转换链接管的爆炸），窗口外保持原版行为。
	 */
	@ModifyVariable(method = "onExplosionHit", at = @At("STORE"), ordinal = 0)
	private boolean mite$suppressVanillaExplosionExperience(boolean doDropExperienceHack) {
		return com.mite.content.MiteExplosionDropContext.wasExploded() ? false : doDropExperienceHack;
	}

	/**
	 * canonical {@code aqz:1327-1329}：{@code info.tile_entity.getCustomInvName()}（{@code asp.java:172}，
	 * 铁砧改名写入的字符串；canonical 判据是 {@code != null}，即空串也算）⇒ 现代
	 * {@code Nameable.getCustomName()}（{@code BlockEntity} 本身不实现 {@code Nameable}，需转换）。
	 */
	@Unique
	private static Component mite$customName(LootParams.Builder params) {
		BlockEntity blockEntity = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY);

		return blockEntity instanceof net.minecraft.world.Nameable nameable ? nameable.getCustomName() : null;
	}

	/**
	 * canonical {@code aqz:1343-1348}：{@code xp = yc.getItem(id_dropped).getExperienceReward(subtype) * num_drops}，
	 * 排除 {@code aqz:1356-1358 canDropExperienceOrbs() = this != T}（青金石块）；随后 {@code aqz:1396-1404 j()}
	 * 按 {@code oa.a(int)} 分档在 {@code (x+0.5, y+0.5, z+0.5)} 生成经验球（**不**合并到既有经验球）。
	 */
	@Unique
	private static void mite$awardExperience(BlockState state, LootParams.Builder params, List<ItemStack> drops) {
		int xp = MiteExplosionConversions.experienceFor(drops, state.getBlock());

		if (xp <= 0) {
			return;
		}

		Vec3 origin = params.getOptionalParameter(LootContextParams.ORIGIN);
		BlockPos pos = origin == null ? BlockPos.ZERO : BlockPos.containing(origin);
		MiteExplosionConversions.dropExperience(params.getLevel(), pos, xp);
	}

	/**
	 * canonical {@code BlockBreakInfo:25-48,347-352} + {@code aqz:1360-1394}：
	 * <ul>
	 * <li>1367 {@code world.O().b("doTileDrops")} 门 ⇒ 现代 {@code doTileDrops}/{@code BLOCK_DROPS}；</li>
	 * <li>1368-1369 {@code info.createEntityItem(stack)}（含三个位置 float）+ {@code entity_item.b = 10}；</li>
	 * <li>1370-1378 {@code wasPickedByPlayer()}/{@code wasWindfall()} 两支——爆炸 info 的 reason 恒为
	 * {@code exploded}（{@code BlockBreakInfo:217/261} 要求 {@code picked}/{@code windfall}）⇒ **不可达**，
	 * 故端口不实现；</li>
	 * <li>1380-1384 {@code wasExploded() ⇒ addToSpawnPendingList(entity, world.I()+1)}；</li>
	 * <li>1386-1388 {@code applyExplosionMotion(info.explosion)}。</li>
	 * </ul>
	 *
	 * <p>端口用 {@code state.getShape(level,pos).bounds()} 的**半尺寸包围盒**近似 R196 的方块碰撞盒
	 * {@code aqz.getBounds}（{@code BlockBreakInfo.createEntityItem} 的三个 float 均落在其中，RNG 步长一致）。
	 */
	@Unique
	private static java.util.function.Consumer<ItemStack> mite$inlineDrop(BlockState state, LootParams.Builder params) {
		var level = params.getLevel();
		var origin = params.getOptionalParameter(LootContextParams.ORIGIN);

		if (origin == null) {
			throw new IllegalStateException("R196 explosion conversion requires block origin");
		}

		var pos = BlockPos.containing(origin);
		var shape = state.getShape(level, pos);
		var bounds = shape.isEmpty() ? new net.minecraft.world.phys.AABB(0.0, 0.0, 0.0, 1.0, 1.0, 1.0) : shape.bounds();
		double centerX = (bounds.minX + bounds.maxX) * 0.5;
		double centerY = (bounds.minY + bounds.maxY) * 0.5;
		double centerZ = (bounds.minZ + bounds.maxZ) * 0.5;
		double minX = centerX + (bounds.minX - centerX) * 0.5;
		double minY = centerY + (bounds.minY - centerY) * 0.5;
		double minZ = centerZ + (bounds.minZ - centerZ) * 0.5;
		double maxX = centerX + (bounds.maxX - centerX) * 0.5;
		double maxY = centerY + (bounds.maxY - centerY) * 0.5;
		double maxZ = centerZ + (bounds.maxZ - centerZ) * 0.5;

		return stack -> {
			if (stack.isEmpty() || !level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.BLOCK_DROPS)) {
				return;
			}

			var random = level.getRandom();
			double x = pos.getX() + random.nextFloat() * (maxX - minX) + minX;
			double y = pos.getY() + random.nextFloat() * (maxY - minY) + minY;
			double z = pos.getZ() + random.nextFloat() * (maxZ - minZ) + minZ;
			var entity = new ItemEntity(level, x, y, z, stack);
			entity.setDefaultPickUpDelay();
			com.mite.content.MiteSpawnPendingList.enqueue(level, entity, level.getOverworldClockTime() + 1L);
			com.mite.content.MiteExplosionDropContext.applyMotion(entity);
		};
	}
}
