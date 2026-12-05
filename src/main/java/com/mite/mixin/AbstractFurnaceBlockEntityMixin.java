package com.mite.mixin;

import com.mite.content.MiteFurnaceHeat;
import com.mite.content.MiteSmelting;
import com.mite.content.MiteFurnaceFuel;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MITE R111/R116/R126/R163：熔炉热量系统。
 *
 * <p>出处：{@code asg.java}（TileEntityFurnace#h 主循环、canSmelt、getHeatLevelRequired）。
 * <ul>
 *   <li>{@code heat_level} 随方块实体存档（asg.java:89/110）；</li>
 *   <li>热度在主循环真正消耗燃料时记录（asg.java:161-176）；</li>
 *   <li>主循环按asg.h顺序执行，不满足canSmelt时立即归零，周期固定200；</li>
 *   <li>燃料槽按SlotFuel限制燃料热度；</li>
 *   <li>前方被实体方块/水阻挡时熄灭（R126/R163）。</li>
 * </ul>
 */
@Mixin(AbstractFurnaceBlockEntity.class)
public class AbstractFurnaceBlockEntityMixin implements com.mite.content.MiteFurnaceState {
	@Shadow
	private int litTimeRemaining;

	@Shadow
	private int cookingTimer;
	@Shadow private int cookingTotalTime;
	@Shadow private int litTotalTime;
	@Shadow protected NonNullList<ItemStack> items;
	@Shadow protected int getBurnDuration(ServerLevel level, ItemStack fuel) { throw new AssertionError(); }

	/** 当前燃烧燃料的热度，对应 MITE 的 {@code heat_level}，随方块实体存档。 */
	@Unique
	private int mite$heatLevel;

	@Override
	public int mite$getHeatLevel() { return this.mite$heatLevel; }

	/** asg.a(slot,stack):60-64不清制作进度；由下一次h()的canSmelt统一决定。 */
	@Inject(method = "setItem", at = @At("HEAD"), cancellable = true)
	private void mite$setOriginalSlot(int slot, ItemStack stack, CallbackInfo ci) {
		BlockEntity entity = (BlockEntity) (Object) this;
		if (MiteFurnaceHeat.furnaceMaxHeat(entity.getBlockState().getBlock()) <= 0) return;
		this.items.set(slot, stack);
		stack.limitSize(64);
		entity.setChanged();
		ci.cancel();
	}

	@Inject(method = "loadAdditional", at = @At("TAIL"))
	private void mite$readHeat(ValueInput input, CallbackInfo ci) {
		if (MiteFurnaceHeat.furnaceMaxHeat(((BlockEntity) (Object) this).getBlockState().getBlock()) <= 0) return;
		this.mite$heatLevel = input.getByteOr("heat_level", (byte) 0);
		// asg.a(NBT):86-89；旧移植存档无原键时迁移现代键，之后统一写原版类型。
		this.litTimeRemaining = input.getShortOr("BurnTime", (short) this.litTimeRemaining);
		this.cookingTimer = input.getShortOr("CookTime", (short) this.cookingTimer);
		this.litTotalTime = input.getShortOr("CurrentItemBurnTime", (short) this.litTotalTime);
		this.cookingTotalTime = 200;
	}

	@Inject(method = "saveAdditional", at = @At("TAIL"))
	private void mite$saveHeat(ValueOutput output, CallbackInfo ci) {
		if (MiteFurnaceHeat.furnaceMaxHeat(((BlockEntity) (Object) this).getBlockState().getBlock()) <= 0) return;
		// asg.b(NBT):95-110，保留强制short/byte转换语义。
		output.putByte("heat_level", (byte) this.mite$heatLevel);
		output.putShort("BurnTime", (short) this.litTimeRemaining);
		output.putShort("CookTime", (short) this.cookingTimer);
		output.putShort("CurrentItemBurnTime", (short) this.litTotalTime);
	}

	@Inject(method = "serverTick", at = @At("HEAD"), cancellable = true)
	private static void mite$furnaceHead(ServerLevel level, BlockPos pos, BlockState state,
			AbstractFurnaceBlockEntity entity, CallbackInfo ci) {
		if (MiteFurnaceHeat.furnaceMaxHeat(state.getBlock()) <= 0) {
			return;
		}

		AbstractFurnaceBlockEntityMixin self = (AbstractFurnaceBlockEntityMixin) (Object) entity;

		// asg.h:151：剩余1tick时跳过堵塞检查；堵塞分支不清除heat_level。
		if (self.litTimeRemaining != 1 && state.hasProperty(AbstractFurnaceBlock.FACING)) {
			Direction facing = state.getValue(AbstractFurnaceBlock.FACING);
			BlockPos frontPos = pos.relative(facing);
			BlockState front = level.getBlockState(frontPos);

			if (front.isFaceSturdy(level, frontPos, facing.getOpposite()) || front.getFluidState().is(FluidTags.WATER)) {
				self.cookingTimer = 0;

				if (self.litTimeRemaining > 0) {
					// asg.h:200-203：isFlooded()（前面材质为水，akc.h）且仍在燃烧 → blockFX(steam)。
					if (front.getFluidState().is(FluidTags.WATER)) {
						com.mite.content.MiteAncientMetalBucket.steamFX(level, pos);
					}

					if (state.getValue(AbstractFurnaceBlock.LIT)) {
						level.setBlockAndUpdate(pos, state.setValue(AbstractFurnaceBlock.LIT, false));
					}
				}
				self.litTimeRemaining = 0; // asg:205，无条件归零，含负数存档边界

				level.blockEntityChanged(pos);
				ci.cancel();
				return;
			}
		}

		// asg.h:152-195：递减→尝试点火→按当前热度加工→切换亮态。
		boolean wasLit = self.litTimeRemaining > 0;
		if (wasLit) self.litTimeRemaining--;
		else self.mite$heatLevel = 0;
		self.cookingTotalTime = 200;
		ItemStack fuel = self.items.get(1);
		if (self.litTimeRemaining == 0
				&& !self.mite$result(level, MiteFurnaceHeat.fuelHeat(fuel)).isEmpty()) {
			self.litTotalTime = self.litTimeRemaining = self.getBurnDuration(level, fuel);
			if (self.litTimeRemaining > 0) {
				self.mite$heatLevel = MiteFurnaceHeat.fuelHeat(fuel);
				var remainder = fuel.getItem().getCraftingRemainder();
				// C4：任意 MITE 金属岩浆桶的容器 = 同材质空桶（canonical wr 无 crafting remainder）。
				ItemStack bucketRemainder = fuel.getItem() instanceof com.mite.content.MiteAncientMetalBucket b
						&& b.content() == com.mite.content.MiteAncientMetalBucket.Content.LAVA
						? new ItemStack(com.mite.content.MiteMetalBuckets.itemFor(b.metal(),
								com.mite.content.MiteAncientMetalBucket.Content.EMPTY))
						: (remainder == null ? ItemStack.EMPTY : remainder.create());
				fuel.shrink(1);
				// asg:166-171：仅消耗栈中最后一个时转换容器。
				if (fuel.isEmpty()) self.items.set(1, bucketRemainder);
			}
		}
		ItemStack result = self.mite$result(level, self.mite$heatLevel);
		if (self.litTimeRemaining > 0 && !result.isEmpty()) {
			if (++self.cookingTimer == 200) {
				self.cookingTimer = 0;
				ItemStack input = self.items.get(0);
				ItemStack output = self.items.get(2);
				if (output.isEmpty()) self.items.set(2, result.copy());
				else output.grow(result.getCount());
				input.shrink(input.is(Items.SAND) ? 4 : 1);
				// asg.smeltItem:296-303：黏土一次额外转换最多3个，受输出剩余容量限制。
				if (input.is(Items.CLAY_BALL) && result.is(Items.BRICK)) {
					output = self.items.get(2);
					int extra = Math.min(output.getMaxStackSize() - output.getCount(), input.getCount());
					if (extra > 3) extra = 3;
					output.grow(extra);
					input.shrink(extra);
				}
			}
		} else self.cookingTimer = 0;
		if (wasLit != (self.litTimeRemaining > 0)) {
			level.setBlockAndUpdate(pos, state.setValue(AbstractFurnaceBlock.LIT, self.litTimeRemaining > 0));
		}
		level.blockEntityChanged(pos);
		ci.cancel();
	}

	/** aab.getSmeltingResult + asg.canSmelt：不以现代额外配方补足原版清单。 */
	@Unique
	private ItemStack mite$result(ServerLevel level, int heat) {
		ItemStack input = this.items.get(0);
		if (input.isEmpty() || heat < MiteFurnaceHeat.requiredHeat(input)) return ItemStack.EMPTY;
		ItemStack result = MiteSmelting.result(input, heat);
		// BlockFurnaceClay.acceptsLargeItems=false + we.isLargeItem；小型方块仍可进入。
		if (com.mite.content.MiteFurnaceItems.rejectsLargeItem(
				((BlockEntity) (Object) this).getBlockState().getBlock(), input)) return ItemStack.EMPTY;
		ItemStack output = this.items.get(2);
		if (result.isEmpty() || (!output.isEmpty() && (!ItemStack.isSameItemSameComponents(output, result)
				|| !(output.getCount() < 64 && output.getCount() < output.getMaxStackSize()
					|| output.getCount() < result.getMaxStackSize())))) return ItemStack.EMPTY;
		return result;
	}

	/** asg.a(stack)只查询时长，不能修改热度，也不求值现代随机组件。 */
	@Inject(method = "getBurnDuration", at = @At("HEAD"), cancellable = true)
	private void mite$recordFuelHeat(ServerLevel level, ItemStack fuelItem, CallbackInfoReturnable<Integer> cir) {
		AbstractFurnaceBlockEntity self = (AbstractFurnaceBlockEntity) (Object) this;
		int maxHeat = MiteFurnaceHeat.furnaceMaxHeat(self.getBlockState().getBlock());

		if (maxHeat <= 0) {
			return;
		}
		cir.setReturnValue(MiteFurnaceFuel.burnTime(fuelItem));
	}

	/** asg.b(slot,stack,side):369-379：底面燃料槽只取空金属桶。 */
	@Inject(method = "canTakeItemThroughFace", at = @At("HEAD"), cancellable = true)
	private void mite$extractBucket(int slot, ItemStack stack, Direction direction, CallbackInfoReturnable<Boolean> cir) {
		if (MiteFurnaceHeat.furnaceMaxHeat(((BlockEntity) (Object) this).getBlockState().getBlock()) <= 0) return;
		boolean emptyBucket = stack.is(Items.BUCKET)
				|| (stack.getItem() instanceof com.mite.content.MiteAncientMetalBucket b
						&& b.content() == com.mite.content.MiteAncientMetalBucket.Content.EMPTY);
		cir.setReturnValue(direction != Direction.DOWN || slot != 1 || emptyBucket);
	}

	/** 自动化入口（漏斗等）也受熔炉材质限制。 */
	@Inject(method = "canPlaceItem", at = @At("HEAD"), cancellable = true)
	private void mite$limitFuelHeat(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		if (slot == 0 && MiteFurnaceHeat.furnaceMaxHeat(((BlockEntity) (Object) this).getBlockState().getBlock()) > 0) {
			// asg.b(slot,stack):345：自动化输入也必须存在原版烧制配方。
			cir.setReturnValue(MiteSmelting.canInsert(((BlockEntity) (Object) this).getBlockState().getBlock(), stack));
			return;
		}
		if (slot != 1) {
			return;
		}

		int maxHeat = MiteFurnaceHeat.furnaceMaxHeat(((BlockEntity) (Object) this).getBlockState().getBlock());

		if (maxHeat > 0) {
			cir.setReturnValue(MiteFurnaceFuel.canInsert(((BlockEntity) (Object) this).getBlockState().getBlock(), stack));
		}
	}
}
