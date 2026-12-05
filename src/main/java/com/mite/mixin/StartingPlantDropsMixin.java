package com.mite.mixin;

import com.mite.content.MiteBiomeColumns;
import com.mite.content.MiteBiomeSampler;
import com.mite.content.MiteBiomeSource;
import com.mite.content.MiteCropHarvest;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** aoz/ant/aqv.dropBlockAsEntityItem：开采与自然树叶掉落共用入口。
 * 植物爆炸chance由aqz:1288归零；不使用现代时运/精准采集掉落表。
 * 草的不合法脱落/self-drop生命周期归05；此处只接玩家开采。
 */
@Mixin(BlockBehaviour.class)
public class StartingPlantDropsMixin {
	@Inject(method = "getDrops", at = @At("HEAD"), cancellable = true)
	private void mite$plantDrops(BlockState state, LootParams.Builder params,
			CallbackInfoReturnable<List<ItemStack>> cir) {
		// R196 aqs.dropBlockAsEntityItem:121-128 恒 return 0 ⇒ 蠹虫宿主（含 copperspine）破坏**永不掉落**，
		// 精准采集也不掉（现代战利品表会用精准采集掉宿主方块，须整体截断）。
		if (com.mite.content.MiteSilverfishHost.isHost(state)) {
			cir.setReturnValue(List.of());
			return;
		}
		// Queries return stacks only; the real harvest rolls and spawns each unit.
		if (state.is(Blocks.VINE)) {
			if (com.mite.content.MiteExplosionDropContext.wasExploded()
					|| params.getOptionalParameter(LootContextParams.EXPLOSION_RADIUS) != null
					|| !(params.getOptionalParameter(LootContextParams.THIS_ENTITY) instanceof net.minecraft.world.entity.LivingEntity)
					|| !com.mite.content.MiteVineHarvest.canSilkHarvest(state, params.getOptionalParameter(LootContextParams.TOOL))) {
				cir.setReturnValue(List.of());
				return;
			}
			int units = com.mite.content.MiteVineHarvest.units(state);
			List<ItemStack> drops = new ArrayList<>(units);
			for (int i = 0; i < units; i++) {
				drops.add(new ItemStack(Items.VINE));
			}
			cir.setReturnValue(drops);
			return;
		}
		// arp:18-26：只有剑族（含刀/匕首）或剪刀实际收获才掉线，空手不掉。
		if (state.is(Blocks.COBWEB)) {
			var tool = params.getOptionalParameter(LootContextParams.TOOL);
			boolean allowed = false;
			if (tool instanceof ItemStack stack) {
				var miteTool = com.mite.content.MiteToolStats.of(stack);
				allowed = stack.getItem() instanceof net.minecraft.world.item.ShearsItem
						|| miteTool != null && java.util.Set.of("sword", "dagger", "knife").contains(miteTool.type())
						|| miteTool == null && stack.is(net.minecraft.tags.ItemTags.SWORDS);
			}
			boolean harvested = params.getOptionalParameter(LootContextParams.THIS_ENTITY) instanceof Player;
			if (allowed && harvested && params.getOptionalParameter(LootContextParams.EXPLOSION_RADIUS) == null) {
				params.getLevel().getRandom().nextFloat(); // aqz chance=1仍消费
				cir.setReturnValue(List.of(new ItemStack(Items.STRING)));
			} else cir.setReturnValue(List.of());
			return;
		}
		// anm:148-151：可可豆荚——未成熟（growth<2）不掉落；成熟掉 1~2 个可可豆
		// （dropBlockAsEntityItem(info, yc.aY.cv, 3, 1, 1.5F)：quantity 1、chance 1.5 ⇒ 恒 1 + 50% 额外单位）。
		if (state.is(Blocks.COCOA)) {
			if (params.getOptionalParameter(LootContextParams.EXPLOSION_RADIUS) != null) {
				cir.setReturnValue(List.of());
				return;
			}
			if (state.getValue(net.minecraft.world.level.block.CocoaBlock.AGE) < 2) {
				cir.setReturnValue(List.of());
				return;
			}
			var cocoaRandom = params.getLevel().getRandom();
			cocoaRandom.nextFloat(); // aqz:1303 quantity=1 的判定（chance 1.5 恒真）
			List<ItemStack> cocoaDrops = new ArrayList<>(2);
			cocoaDrops.add(new ItemStack(Items.COCOA_BEANS));
			if (cocoaRandom.nextFloat() < 0.5F) { // aqz:1331 chance-1 = 0.5 的额外单位
				cocoaDrops.add(new ItemStack(Items.COCOA_BEANS));
			}
			cir.setReturnValue(cocoaDrops);
			return;
		}
		// apl:79-89. List queries do not spawn entities; the gameplay path interleaves spawns.
		if (state.is(Blocks.NETHER_WART)) {
			if (params.getOptionalParameter(LootContextParams.EXPLOSION_RADIUS) != null) {
				cir.setReturnValue(List.of());
				return;
			}
			var held = params.getOptionalParameter(LootContextParams.TOOL);
			int fortune = params.getOptionalParameter(LootContextParams.THIS_ENTITY) instanceof net.minecraft.world.entity.LivingEntity
					&& held instanceof ItemStack stack
					? com.mite.content.MiteEnchantments.itemLevel(stack, "minecraft:fortune") : 0;
			List<ItemStack> drops = new ArrayList<>();
			com.mite.content.MiteNetherWartHarvest.emit(params.getLevel().getRandom(), state, fortune, drops::add);
			cir.setReturnValue(drops);
			return;
		}
		int kind = state.is(Blocks.OAK_LEAVES) ? 0 : state.is(Blocks.SPRUCE_LEAVES) ? 1
				: state.is(Blocks.BIRCH_LEAVES) ? 2 : state.is(Blocks.JUNGLE_LEAVES) ? 3 : -1;
		boolean bush = state.is(Blocks.DEAD_BUSH);
		boolean grass = state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN);
		if (state.getBlock() instanceof com.mite.content.MiteDeadCropBlock) {
			cir.setReturnValue(List.of());
			return;
		}
		if (state.is(com.mite.content.MiteBlocks.WITHERWOOD)) {
			// ant:65-82：witherwood（metadata 1）——`wasNotLegal() || wasSelfDropped()` → super（掉自身）；
			// 否则 50% 木棍（表 `random_chance 0.5`）。现代「无实体破坏」= 支撑消失(wasNotLegal)/自掉，
			// 有玩家实体 = 玩家破坏 → 交表 50% 木棍。爆炸（akc.l）→ 0。
			if (params.getOptionalParameter(LootContextParams.EXPLOSION_RADIUS) != null) {
				cir.setReturnValue(List.of());
				return;
			}
			if (!(params.getOptionalParameter(LootContextParams.THIS_ENTITY) instanceof Player)) {
				cir.setReturnValue(List.of(new ItemStack(state.getBlock().asItem())));
			}

			return;
		}
		boolean cropSupported = MiteCropHarvest.supports(state);
		if (kind < 0 && !bush && !grass && !cropSupported) return;
		// aqz:1285-1292：爆炸只对材质 akc.x/y/s 打 0.4 折、akc.k/z/l/E 归零；
		// 树叶材质 `akc.tree_leaves`（aoz:18）**不在任何折扣档** ⇒ 爆炸时照常走 aoz:224 掉落表（SF-0007）。
		if (kind < 0 && params.getOptionalParameter(LootContextParams.EXPLOSION_RADIUS) != null) {
			cir.setReturnValue(List.of());
			return;
		}
		var level = params.getLevel();
		var random = level.getRandom();
		if (cropSupported) {
			// anr.dropBlockAsEntityItem:324-356：普通玩家收获才进入MITE作物掉落链。
			if (com.mite.content.MiteCropState.isDead(state)) {
				cir.setReturnValue(List.of());
				return;
			}
			BlockPos cropPos = BlockPos.containing(params.getParameter(LootContextParams.ORIGIN));
			boolean blighted = MiteCropHarvest.isBlighted(level, cropPos, state);
			int age = state.getValue(CropBlock.AGE);
			// apt:27-37 precedes the superclass blight and maturity gates.
			if (state.is(Blocks.POTATOES) && (blighted || age > 0 && age < 7)) {
				random.nextFloat();
				cir.setReturnValue(List.of(new ItemStack(Items.POISONOUS_POTATO)));
				return;
			}
			// apt's override precedes anr's cause gate; ordinary non-player destruction has no crop loot.
			if (!(params.getOptionalParameter(LootContextParams.THIS_ENTITY) instanceof Player)) {
				cir.setReturnValue(List.of());
				return;
			}
			if (state.is(com.mite.content.MiteBlocks.ONIONS) && (blighted || age > 0 && age < 7)) {
				cir.setReturnValue(List.of());
				return;
			}
			if (blighted) {
				cir.setReturnValue(List.of());
				return;
			}
			if (age == 0) {
				random.nextFloat(); // aqz.dropBlockAsEntityItem: chance=1 still samples.
				cir.setReturnValue(state.is(Blocks.WHEAT)
						? List.of(new ItemStack(Items.WHEAT_SEEDS))
						: state.is(Blocks.CARROTS)
						? List.of(new ItemStack(Items.CARROT))
						: state.is(Blocks.POTATOES) ? List.of(new ItemStack(Items.POTATO))
						: List.of(new ItemStack(com.mite.content.MiteFoods.ONION_ITEM)));
				return;
			}
			if (age < 7) {
				// anr:351-353 / apt:27-37：已经开始生长但未成熟时不掉落。
				cir.setReturnValue(List.of());
				return;
			}
			// A loot query collects stacks without spawning entities or drawing positions.
			List<ItemStack> products = new ArrayList<>();
			MiteCropHarvest.emitMature(level, state, params.getOptionalParameter(LootContextParams.TOOL), products::add);
			cir.setReturnValue(products);
			return;
		}
		if (grass) {
			// aqv:63-69：`!wasSelfDropped && !wasNotLegal` 时，
			//   `wasHarvestedByPlayer && getItemSubtype(metadata)==1`（tallgrass）→ `yc.U`（小麦种子）数量1 概率0.2；fern(subtype2)→0；
			// 否则（`wasSelfDropped || wasNotLegal`）→ super（掉自身）。
			if (params.getOptionalParameter(LootContextParams.THIS_ENTITY) instanceof Player) {
				cir.setReturnValue(state.is(Blocks.SHORT_GRASS) && random.nextFloat() < 0.2F
						? List.of(new ItemStack(Items.WHEAT_SEEDS)) : List.of());
			} else {
				// 现代「无实体破坏」= R196 wasNotLegal（支撑消失：aqz.checkIfNotLegal:1102-1108 → onNotLegal:1092-1100）
				// 或 self_dropped（aoz:211 树叶衰减/arf:103 雪层等）；两者均 → super 掉自身。
				cir.setReturnValue(List.of(new ItemStack(state.getBlock().asItem())));
			}
			return;
		}
		if (bush) {
			cir.setReturnValue(random.nextFloat() < 0.05F ? List.of(new ItemStack(Items.STICK)) : List.of());
			return;
		}
		// 原metadata bit4保存人工放置身份；现代PERSISTENT具有相同放置/保存用途。
		if (state.getValue(LeavesBlock.PERSISTENT)) {
			cir.setReturnValue(List.of());
			return;
		}
		BlockPos pos = BlockPos.containing(params.getParameter(LootContextParams.ORIGIN));
		var columns = ((AttachmentTarget) level.getChunkAt(pos)).getAttached(MiteBiomeColumns.TYPE);
		var biome = columns == null ? level.getBiome(pos).unwrapKey().orElse(null)
				: MiteBiomeSource.keyFor(columns.get((pos.getX() & 15) + (pos.getZ() & 15) * 16));
		boolean swamp = MiteBiomeSource.keyFor(MiteBiomeSampler.SWAMPLAND).equals(biome)
				|| MiteBiomeSource.keyFor(MiteBiomeSampler.SWAMP_RIVER).equals(biome) || Biomes.SWAMP.equals(biome);
		boolean jungle = MiteBiomeSource.keyFor(MiteBiomeSampler.JUNGLE).equals(biome)
				|| MiteBiomeSource.keyFor(MiteBiomeSampler.JUNGLE_HILLS).equals(biome)
				|| MiteBiomeSource.keyFor(MiteBiomeSampler.JUNGLE_RIVER).equals(biome) || Biomes.JUNGLE.equals(biome);
		if (swamp && random.nextInt(2) == 0) {
			cir.setReturnValue(List.of());
			return;
		}
		// aoz:232-239：前一项成功立即返回，不能独立抽取全部掉落。
		if (random.nextFloat() < 0.01F) {
			cir.setReturnValue(List.of(new ItemStack(switch (kind) {
				case 0 -> Items.OAK_SAPLING; case 1 -> Items.SPRUCE_SAPLING;
				case 2 -> Items.BIRCH_SAPLING; default -> Items.JUNGLE_SAPLING;
			})));
		} else if (random.nextFloat() < 0.05F) {
			cir.setReturnValue(List.of(new ItemStack(Items.STICK)));
		} else if ((kind == 0 || kind == 3) && random.nextFloat() < 0.005F) {
			var fruit = kind == 3 ? Identifier.fromNamespaceAndPath("mite", "banana")
					: jungle ? Identifier.fromNamespaceAndPath("mite", "orange") : Identifier.withDefaultNamespace("apple");
			cir.setReturnValue(List.of(new ItemStack(BuiltInRegistries.ITEM.getOptional(fruit).orElseThrow())));
		} else {
			cir.setReturnValue(List.of());
		}
	}
}
