package com.mite.mixin;

import com.mite.content.MiteEggGate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** ze:78–200 normal (non-development) egg placement, including vanilla eggs. */
@Mixin(SpawnEggItem.class)
public abstract class R196SpawnEggUseMixin extends Item {
	protected R196SpawnEggUseMixin(Properties properties) { super(properties); }

	/** ze:43–74; nk:47–52. No non-ageable baby creation and no arbitrary entity-data application. */
	@Inject(method = "spawnOffspringFromSpawnEgg", at = @At("HEAD"), cancellable = true)
	private static void mite$newborn(Player player, Mob parent,
			net.minecraft.world.entity.EntityType<? extends Mob> type, ServerLevel level,
			net.minecraft.world.phys.Vec3 pos, ItemStack stack,
			CallbackInfoReturnable<java.util.Optional<Mob>> cir) {
		cir.setReturnValue(java.util.Optional.empty());
		// canonical ze:43-48：`entity instanceof nk`（AgeableMob）+ `nt.a(subtype).isAssignableFrom(entity.getClass())`。
		// 现代 SpawnEggItem.spawnsEntity 是**精确类型相等** ⇒ 以 MiteEggGate 承载 canonical 类资格（狼蛋→恐狼/地狱犬、
		// 牛蛋→蘑菇牛；现代 Cow/MushroomCow 并列 ⇒ 显式登记）。
		if (!(parent instanceof net.minecraft.world.entity.AgeableMob ageable)
				|| !MiteEggGate.acceptsEggFor(stack, parent)) return;
		var newborn = ageable.getBreedOffspring(level, ageable);
		if (newborn == null) return;
		newborn.setAge(-64000);
		newborn.snapTo(parent.getX(), parent.getY(), parent.getZ(), 0.0F, 0.0F);
		if (!level.addFreshEntity(newborn)) return;
		if (stack.has(DataComponents.CUSTOM_NAME)) newborn.setCustomName(stack.get(DataComponents.CUSTOM_NAME));
		if (!player.getAbilities().instabuild) stack.shrink(1);
		cir.setReturnValue(java.util.Optional.of(newborn));
	}

	@Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
	private void mite$place(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
		cir.setReturnValue(mite$spawn(context.getLevel(), context.getPlayer(), context.getItemInHand(),
				context.getClickedPos(), context.getClickedFace()));
	}

	@Inject(method = "use", at = @At("HEAD"), cancellable = true)
	private void mite$use(Level level, Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
		BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
		cir.setReturnValue(hit.getType() == HitResult.Type.BLOCK
				? mite$spawn(level, player, player.getItemInHand(hand), hit.getBlockPos(), hit.getDirection())
				: InteractionResult.PASS);
	}

	private static InteractionResult mite$spawn(Level level, Player player, ItemStack stack, BlockPos pos, Direction face) {
		if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
		var type = SpawnEggItem.getType(stack);
		if (type == null) return InteractionResult.FAIL;
		var entity = type.create(server, EntitySpawnReason.SPAWN_ITEM_USE);
		if (!(entity instanceof Mob mob)) return InteractionResult.FAIL;
		var state = level.getBlockState(pos);
		BlockPos neighbor = pos.relative(face);
		double offset = 0.0F;
		if (face == Direction.UP) {
			if (state.getBlock() instanceof FenceBlock || state.getBlock() instanceof FenceGateBlock) offset = 0.5F;
			else if (state.getBlock() instanceof FarmlandBlock) offset = 0.0625F;
			else {
				var shape = state.getShape(level, pos);
				offset = (float) (shape.isEmpty() ? 1.0 : shape.max(Direction.Axis.Y)) - 1.0F;
			}
			if (state.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock
					&& type == com.mite.content.MiteEntities.EARTH_ELEMENTAL) neighbor = neighbor.below();
		}
		double y = neighbor.getY() + offset;
		if (face == Direction.DOWN && mob.getBbHeight() > 1.0F) y -= mob.getBbHeight() - 1.0F;
		mob.snapTo(neighbor.getX() + 0.5F, y, neighbor.getZ() + 0.5F,
				Mth.wrapDegrees(server.getRandom().nextFloat() * 360.0F), 0.0F);
		mob.yHeadRot = mob.getYRot();
		mob.yBodyRot = mob.getYRot();
		mob.finalizeSpawn(server, server.getCurrentDifficultyAt(mob.blockPosition()), EntitySpawnReason.SPAWN_ITEM_USE, null);
		if (!server.addFreshEntity(mob)) return InteractionResult.FAIL;
		mob.playAmbientSound();
		if (stack.has(DataComponents.CUSTOM_NAME)) mob.setCustomName(stack.get(DataComponents.CUSTOM_NAME));
		if (player == null || !player.getAbilities().instabuild) stack.shrink(1);
		return InteractionResult.SUCCESS;
	}
}
