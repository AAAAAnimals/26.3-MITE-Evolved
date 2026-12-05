package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteAgricultureClimate;
import com.mite.content.MiteAiWorld;
import com.mite.content.MiteBiomeCatalog;
import com.mite.content.MiteEnchantments;
import com.mite.content.MiteExplosionDropContext;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * B 裁决：R196 没有蠕虫**生物**，但有蠕虫**物品**（{@code yc.wormRaw}/{@code wormCooked}）与
 * 「草方块掉蠕虫」——{@code aon.dropBlockAsEntityItem:170-192}（{@code aon} = 草方块，legacy id 2）：
 *
 * <pre>
 * if (info.wasHarvestedByPlayer() &amp;&amp; !world.isFreezing(x, z)) {
 *     int fortune = info.getHarvesterFortune();          // aaw.f:172-174 = aau.u.z(幸运) 在手持物上的等级
 *     if (fortune &gt; 3) fortune = 3;
 *     if (world.isInRain(x, y + 1, z)) fortune += 12;
 *     if (fortune &gt; 14) fortune = 14;
 *     if (world.s.nextInt(16 - fortune) == 0) {
 *         return this.dropBlockAsEntityItem(info, yc.wormRaw);
 *     }
 * }
 * return this.dropBlockAsEntityItem(info, aqz.A.cF);      // 否则掉泥土
 * </pre>
 *
 * <p>端口自造蠕虫生物已删除（见 {@code NonR196MobRemovalCheck}）；本 mixin 只改**草方块被玩家破坏时的掉落**
 * （在 {@code Block.dropResources} 中替换掉落列表，保留共用落点与 {@code spawnAfterBreak}）。
 *
 * <p>有 R196 群系列数据时，两处冻结判断都使用该列，并复用 {@code MiteAiWorld.isInRain}
 * 的降水强度、血月、见天和降水高度门。无列数据时保留现代温度和降雨回退，世界 RNG 对应 {@code level.getRandom()}。
 */
@Mixin(Block.class)
public class R196GrassWormDropMixin {
	@WrapOperation(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemInstance;)Ljava/util/List;"))
	private static List<ItemStack> mite$r196GrassDrops(BlockState state, ServerLevel server, BlockPos pos,
			BlockEntity blockEntity, Entity breaker, ItemInstance tool, Operation<List<ItemStack>> original) {
		if (!state.is(Blocks.GRASS_BLOCK) || !(breaker instanceof Player player) || MiteExplosionDropContext.wasExploded()) {
			return original.call(state, server, pos, blockEntity, breaker, tool);
		}

		ItemStack drop;
		if (MiteEnchantments.canSilkHarvestBlock(state, tool)) {
			drop = new ItemStack(Blocks.GRASS_BLOCK);
		} else if (mite$wormRoll(server, pos, player.getMainHandItem())) {
			var item = BuiltInRegistries.ITEM.getOptional(Identifier.parse("mite:worm_raw")).orElseThrow();
			drop = new ItemStack(item);
		} else {
			drop = new ItemStack(Blocks.DIRT);
		}
		return server.getRandom().nextFloat() < 1.0F ? List.of(drop) : List.of();
	}

	/** R196 {@code aon.dropBlockAsEntityItem:170-192} 的判定与随机抽取。 */
	private static boolean mite$wormRoll(ServerLevel level, BlockPos pos, ItemStack tool) {
		var biome = MiteBiomeCatalog.find(MiteAgricultureClimate.biomeId(level, pos));
		float temperature = biome != null ? biome.temperature : level.getBiome(pos).value().getBaseTemperature();
		if (temperature <= 0.15F) {
			return false;
		}

		int fortune = MiteEnchantments.itemLevel(tool, "minecraft:fortune");
		if (fortune > 3) {
			fortune = 3;
		}

		BlockPos above = pos.above();
		boolean rain = biome != null
				? MiteAiWorld.isInRain(level, above.getX(), above.getY(), above.getZ())
				: level.getBiome(above).value().getBaseTemperature() > 0.15F && level.isRainingAt(above);
		if (rain) {
			fortune += 12;
		}

		if (fortune > 14) {
			fortune = 14;
		}

		return level.getRandom().nextInt(16 - fortune) == 0;
	}
}
