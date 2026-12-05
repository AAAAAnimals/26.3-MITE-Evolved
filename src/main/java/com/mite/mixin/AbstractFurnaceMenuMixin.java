package com.mite.mixin;

import com.mite.content.MiteFurnaceHeat;
import com.mite.content.MiteFurnaceSizzle;
import com.mite.content.MiteFurnaceSizzleState;
import com.mite.content.MiteSmelting;
import com.mite.content.MiteMenuPlayerContext;
import com.mite.content.MiteFurnaceFuel;
import com.mite.content.MiteFurnaceContainers;
import com.mite.content.MiteDataSlotAdder;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MITE R111.3 / F03：GUI 燃料槽同样受熔炉材质热度限制。
 *
 * <p>出处：{@code SlotFuel.java:10-12}（fuelHeat &lt;= furnace.getMaxHeatLevel()）。
 * 26.3 的 {@code FurnaceFuelSlot.mayPlace} 只查 {@code isFuel}，不查材质，故在此拦截，
 * 覆盖鼠标点击与 shift-click（quickMoveStack 也走 isFuel）。
 */
@Mixin(AbstractFurnaceMenu.class)
public class AbstractFurnaceMenuMixin implements MiteFurnaceSizzleState {
	@Shadow
	@Final
	private Container container;

	@Shadow
	@Final
	private ContainerData data;

	/** canonical {@code vp:7 prevent_sizzle_sound = true}（每容器各一份，随菜单实例存活）。 */
	@Unique
	private boolean mite$preventSizzleSound = true;

	/** canonical {@code vp:8 sizzle_sound_cooldown}。 */
	@Unique
	private int mite$sizzleSoundCooldown;

	/**
	 * canonical {@code vp.b:65-80}（{@code uy.b()} = 现代 {@code AbstractContainerMenu.broadcastChanges()} TAIL）。
	 *
	 * <p>索引口径（26.3 {@code AbstractFurnaceBlockEntity.dataAccess}）：0=BurnTime({@code litTimeRemaining})、
	 * 1=litTotalTime、2=CookTime({@code cookingTimer})、3=cookingTotalTime。
	 */
	@Override
	public void mite$furnaceSizzleTick() {
		if (!(this.container instanceof BlockEntity entity) || entity.getLevel() == null
				|| entity.getLevel().isClientSide()) {
			return;
		}

		AbstractFurnaceMenu self = (AbstractFurnaceMenu) (Object) this;
		ItemStack input = self.getSlot(0).getItem();
		ItemStack fuel = self.getSlot(1).getItem();
		ItemStack output = self.getSlot(2).getItem();
		int burnTime = this.data.get(0);
		int cookTime = this.data.get(2);

		// vp:65-71：冷却到位时可清除「本轮已放过」标志（输入为空，或燃料/输出有缺且不再燃烧）。
		if (this.mite$sizzleSoundCooldown == 0) {
			if (input.isEmpty() || ((fuel.isEmpty() || output.isEmpty()) && burnTime == 0)) {
				this.mite$preventSizzleSound = false;
			}
		} else if (this.mite$sizzleSoundCooldown > 0) {
			this.mite$sizzleSoundCooldown--;
		}

		// vp:73-80：输入非空 且 BurnTime>0 且 CookTime==1 ⇒ 肉类且未放过时放一次 sizzle。
		if (!input.isEmpty() && burnTime > 0 && cookTime == 1
				&& MiteFurnaceSizzle.isR196ItemMeat(input) && !this.mite$preventSizzleSound) {
			BlockPos pos = entity.getBlockPos();
			MiteFurnaceSizzle.play(entity.getLevel(), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
			this.mite$preventSizzleSound = true;
			this.mite$sizzleSoundCooldown = 100;
		}
	}

	/** vp.b:56-64热度变化同步；额外炉体ID用于现代客户端SimpleContainer适配。 */
	@Inject(method = "<init>(Lnet/minecraft/world/inventory/MenuType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/world/inventory/RecipeBookType;ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/Container;Lnet/minecraft/world/inventory/ContainerData;)V", at = @At("RETURN"))
	private void mite$syncFurnaceState(CallbackInfo ci) {
		((MiteDataSlotAdder) (Object) this).mite$addDataSlot(MiteFurnaceContainers.identitySlot(this.container));
		((MiteDataSlotAdder) (Object) this).mite$addDataSlot(MiteFurnaceContainers.heatSlot(this.container));
	}

	@Inject(method = "canSmelt", at = @At("HEAD"), cancellable = true)
	private void mite$originalSmeltingInputs(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		var block = MiteFurnaceContainers.block(this.container);
		if (MiteFurnaceHeat.furnaceMaxHeat(block) > 0) {
			// canonical vp:120-124（快捷搬运分流）＝ `getSmeltingResult != null && canPlayerAddItemToSmelt(...)`；
			// 现代 quickMoveStack:101 是 canSmelt(ItemStack) 的**唯一**调用点 ⇒ 门失败即走 else 燃料/背包分支（同 canonical）。
			// 玩家上下文由 AbstractContainerMenuMixin 在 clicked HEAD/RETURN 压栈（mayPlace 与快捷搬运共用）。
			cir.setReturnValue(MiteSmelting.hasRecipe(stack)
					&& MiteSmelting.canPlayerAddItemToSmelt(MiteMenuPlayerContext.get(), stack));
		}
	}

	@Inject(method = "isFuel", at = @At("HEAD"), cancellable = true)
	private void mite$limitFuelByMaterial(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		var block = MiteFurnaceContainers.block(this.container);
		if (block != null) {
			int maxHeat = MiteFurnaceHeat.furnaceMaxHeat(block);

			if (maxHeat > 0) {
				cir.setReturnValue(MiteFurnaceFuel.canInsert(block, stack));
			}
		}
	}
}
