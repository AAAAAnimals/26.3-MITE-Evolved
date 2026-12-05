package com.mite.mixin;

import com.mite.content.MiteGravelDrops;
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
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** aoo玩家开采砂砾：替换实际掉落表入口，掉落实体仍由Block.dropResources生成。 */
@Mixin(Block.class)
public class GravelHarvestDropsMixin {
	@Inject(method="getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemInstance;)Ljava/util/List;",at=@At("HEAD"),cancellable=true)
	private static void mite$gravel(BlockState state, ServerLevel level, BlockPos pos, BlockEntity blockEntity,
			Entity breaker, ItemInstance tool, CallbackInfoReturnable<List<ItemStack>> cir) {
		boolean nether = state.is(com.mite.content.MiteBlocks.NETHER_GRAVEL);
		if ((!nether && !state.is(Blocks.GRAVEL)) || !(breaker instanceof Player player)
				|| com.mite.content.MiteExplosionDropContext.wasExploded()) return;
		if (com.mite.content.MiteEnchantments.canSilkHarvestBlock(state, tool)) {
			level.getRandom().nextFloat(); // aqz:1153-1163,1302-1303: self-drop consumes one roll.
			cir.setReturnValue(List.of(new ItemStack(state.getBlock())));
			return;
		}
		int fortune = com.mite.content.MiteEnchantments.itemLevel(player.getMainHandItem(), "minecraft:fortune");
		var random=new java.util.random.RandomGenerator() {
			@Override public long nextLong(){return level.getRandom().nextLong();}
			@Override public int nextInt(int bound){return level.getRandom().nextInt(bound);}
		};
		var drop=MiteGravelDrops.roll(random, nether ? 2 : 0, false, true, fortune);
		if (drop == MiteGravelDrops.Drop.GRAVEL) {
			level.getRandom().nextFloat(); // aqz:1303: guaranteed self-drop still rolls.
			cir.setReturnValue(List.of(new ItemStack(state.getBlock())));
			return;
		}
		// canonical aoo:71-73：玩家开采且掉 flint/chipFlint → kp.flintFinder（工单 #38）。
		if (breaker instanceof net.minecraft.server.level.ServerPlayer serverPlayer
				&& (drop == MiteGravelDrops.Drop.FLINT || drop == MiteGravelDrops.Drop.FLINT_CHIP)) {
			com.mite.content.MiteAchievementGrant.grant(serverPlayer,
					com.mite.content.MiteAchievement.byStatId(com.mite.content.MiteAchievement.STAT_ID_BASE + 114));
		}
		String id=switch(drop) {
			case GRAVEL -> throw new AssertionError("Gravel self-drop already handled");
			case FLINT->"minecraft:flint";case FLINT_CHIP->"mite:flint_shard";
			case GOLD_NUGGET->"minecraft:gold_nugget";case ADAMANTIUM_NUGGET->"mite:adamantium_nugget";
			default->"mite:"+drop.name().toLowerCase(java.util.Locale.ROOT);
		};
		var item=BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElseThrow(()->new IllegalStateException("Missing R196 gravel drop "+id));
		level.getRandom().nextFloat(); // aqz:1303, after aoo:67-73 side effects.
		cir.setReturnValue(List.of(new ItemStack(item)));
	}
}
