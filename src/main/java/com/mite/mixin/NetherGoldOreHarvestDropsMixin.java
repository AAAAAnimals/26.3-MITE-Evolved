package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteSkill;
import com.mite.content.MiteSkillSettings;
import com.mite.content.W01OreState;
import com.mite.player.MitePlayerData;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * apr:46-98 and aqz:1217-1219,1274-1338. Each successful unit is spawned before the
 * fortune draw, so its three world-random position draws stay between the two dice.
 * The existing dropResources state/delay wrappers enclose this original getDrops call site.
 */
@Mixin(Block.class)
public class NetherGoldOreHarvestDropsMixin {
	@WrapOperation(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemInstance;)Ljava/util/List;"))
	private static List<ItemStack> mite$r196OreUnits(BlockState state, ServerLevel level, BlockPos pos,
			BlockEntity blockEntity, Entity breaker, ItemInstance tool, Operation<List<ItemStack>> original) {
		Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
		boolean netherGold = id != null && id.getNamespace().equals("mite") && id.getPath().equals("nether_gold_ore");
		boolean redstone = id != null && id.getNamespace().equals("minecraft") && id.getPath().equals("redstone_ore");
		if (!(breaker instanceof Player player) || id == null || (!netherGold && !redstone && !W01OreState.isAprOre(id))) {
			return original.call(state, level, pos, blockEntity, breaker, tool);
		}

		// jw:133-164 snapshots Silk before wear; it bypasses ordinary ore drops entirely.
		if (com.mite.content.MiteEnchantments.canSilkHarvestBlock(state, tool)) {
			if (level.getRandom().nextFloat() < 1.0F) {
				Block.popResource(level, pos, new ItemStack(state.getBlock()));
			}
			return List.of();
		}

		boolean noMiningSkill = !redstone && MiteSkillSettings.of(level).skillsEnabled()
				&& !((MitePlayerData) breaker).mite$hasSkill(MiteSkill.MINING);
		RandomSource random = level.getRandom();
		ItemStack drop;
		int quantity;
		float chance;
		if (noMiningSkill) {
			// apr:67-69 returns aqz's stacked block; no fortune and no lapis quantity draw.
			drop = new ItemStack(state.getBlock());
			quantity = 1;
			chance = 1.0F;
		} else {
			drop = netherGold ? new ItemStack(state.getBlock()) : redstone
					? new ItemStack(net.minecraft.world.item.Items.REDSTONE) : mite$aprDrop(state, id);
			quantity = redstone || id.getPath().equals("lapis_ore") ? 3 + random.nextInt(3) : 1;
			int fortune = com.mite.content.MiteEnchantments.itemLevel(player.getMainHandItem(), "minecraft:fortune");
			// apr:92: only a self block result suppresses fortune; placed coal/gems still use it.
			boolean suppressFortune = drop.is(state.getBlock().asItem()) && W01OreState.isPlaced(state);
			chance = suppressFortune ? 1.0F : 1.0F + fortune * 0.1F;
		}

		int successfulUnits = 0;
		if (!drop.isEmpty() && quantity >= 1 && !(chance <= 0.0F)) {
			for (int i = 0; i < quantity; i++) {
				if (random.nextFloat() < chance) {
					Block.popResource(level, pos, drop.copy());
					if (chance > 1.0F && random.nextFloat() < chance - 1.0F) {
						Block.popResource(level, pos, drop.copy());
					}
					successfulUnits++;
				}
			}
		}
		// aqz:1338,1343-1347: fortune's second item does not increment the XP quantity.
		int experience = com.mite.content.MiteSmelting.experienceReward(drop, successfulUnits);
		if (com.mite.content.MiteExperienceOrbDrops.awardLargeIfNeeded(level,
				net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.world.phys.Vec3.ZERO, experience)) {
			return List.of();
		}
		while (experience > 0) {
			int value = net.minecraft.world.entity.ExperienceOrb.getExperienceValue(experience);
			experience -= value;
			var orb = new net.minecraft.world.entity.ExperienceOrb(net.minecraft.world.entity.EntityTypes.EXPERIENCE_ORB, level);
			orb.setPos(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
			((W01ExperienceOrbValueAccess) orb).mite$setR196OrbValue(value);
			orb.setDeltaMovement((float) (Math.random() * 0.2F - 0.1F) * 2.0F,
					(float) (Math.random() * 0.2) * 2.0F,
					(float) (Math.random() * 0.2F - 0.1F) * 2.0F);
			level.addFreshEntity(orb);
		}
		return List.of();
	}

	@WrapOperation(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;spawnAfterBreak(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/item/ItemStack;Z)V"))
	private static void mite$noSecondOreXp(BlockState state, ServerLevel level, BlockPos pos, ItemStack tool,
			boolean spawnExperience, Operation<Void> original,
			@com.llamalad7.mixinextras.sugar.Local(argsOnly = true) Entity breaker) {
		Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
		if (breaker instanceof Player && id != null && (W01OreState.isAprOre(id)
				|| id.toString().equals("mite:nether_gold_ore") || id.toString().equals("minecraft:redstone_ore"))) return;
		original.call(state, level, pos, tool, spawnExperience);
	}

	private static ItemStack mite$aprDrop(BlockState state, Identifier id) {
		return switch (id.getPath()) {
			case "coal_ore" -> new ItemStack(net.minecraft.world.item.Items.COAL);
			case "diamond_ore" -> new ItemStack(net.minecraft.world.item.Items.DIAMOND);
			case "lapis_ore" -> new ItemStack(net.minecraft.world.item.Items.LAPIS_LAZULI);
			case "emerald_ore" -> new ItemStack(net.minecraft.world.item.Items.EMERALD);
			case "nether_quartz_ore" -> new ItemStack(net.minecraft.world.item.Items.QUARTZ);
			default -> new ItemStack(state.getBlock());
		};
	}
}
