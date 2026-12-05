package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Unique;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mite.content.MiteEnchantData;
import com.mite.content.MiteEnchantSelection;
import com.mite.content.MiteEnchantTable;
import com.mite.content.MiteEnchantments;
import com.mite.content.MiteBlocks;

import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.util.RandomSource;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 附魔台（{@code vm extends uy}）语义接入现代 {@code EnchantmentMenu}。
 *
 * <p><b>路线</b>：把 R196 {@code vm} 的语义逐块接到现代 {@code EnchantmentMenu} 上——
 * 选项等级用 R196 {@code vm.calcEnchantmentLevelsForSlot}（书架可达性 + 台功率 + 附魔能力折减 + `(1+slot)/3 ±0.1`）；
 * 花费用 R196 {@code aau.getExperienceCost}=levels×100（扣**总经验** {@code totalExperience}，不按等级、不需青金石）；
 * 输入槽按 R196 改为**单槽**（构造期移除现代第 2 槽）。
 *
 * <p>已接线清单（canonical → 本类方法）：
 * {@code vm.b:218-265 quickMoveStack}、{@code vm.a(mo):130-150 slotsChanged}、
 * {@code aaw.b 附魔选择}（→ {@link com.mite.content.MiteEnchantSelection}，见 {@code getEnchantmentList}）、
 * {@code vm.a(uf,int):152-199 clickMenuButton}、{@code vm:201-215 stillValid}、
 * 水瓶/未附魔金苹果特例（{@code vm:158-168}）。
 *
 * <p>已知结构性冗余（非行为差异）：{@code clickMenuButton} 对特殊输入多判了一个 {@code costs[i]==2}，
 * canonical 无此判据；但 {@code slotsChanged} 对特殊输入恒置 2，故行为等价。
 *
 * <p>注意：本 mixin 把现代 {@code clickMenuButton} 整体替换为 R196 语义（HEAD + cancel）。
 */
@Mixin(EnchantmentMenu.class)
public abstract class MiteEnchantMenuMixin {
	@Shadow @Final private Container enchantSlots;
	@Shadow @Final private ContainerLevelAccess access;
	@Shadow @Final private RandomSource random;
	@Shadow @Final private DataSlot enchantmentSeed;
	@Shadow public int[] costs;
	@Shadow public int[] enchantClue;
	@Shadow public int[] levelClue;
	@Shadow private List<EnchantmentInstance> getEnchantmentList(RegistryAccess access, ItemStack itemStack,
			int slot, int enchantmentCost) {
		throw new AssertionError();
	}



	/**
	 * R196 {@code vm:14} 为**单槽**（{@code new vn(this, "Enchant", true, 1)}，槽位 {@code (25,47)}）；现代
	 * {@code EnchantmentMenu} 为双槽（槽 0 物品 {@code (15,47)}、槽 1 青金石 {@code (35,47)}）——
	 * 移除青金石槽并把物品槽替换为 R196 坐标（现代 {@code Slot.x/y} 为 {@code final}，故替换槽对象）。
	 */
	@Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V",
			at = @At("RETURN"))
	private void mite$singleEnchantSlot(CallbackInfo ci) {
		MiteContainerMenuInvoker menu = (MiteContainerMenuInvoker) (Object) this;
		menu.mite$slots().remove(1);
		menu.mite$lastSlots().remove(1);
		menu.mite$remoteSlots().remove(1);
		menu.mite$slots().set(0, new Slot(this.enchantSlots, 0, 25, 47) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				if (stack.isEmpty()) {
					return false;
				}
				if (stack.is(Items.BOOK) || isSpecialInput(stack)) {
					return true;
				}
				var components = stack.getItem().components();
				var enchantable = components.get(DataComponents.ENCHANTABLE);
				return stack.getItem().getDefaultMaxStackSize() == 1
						&& components.getOrDefault(DataComponents.MAX_DAMAGE, 0) > 0
						&& enchantable != null && enchantable.value() > 0 && !stack.isEnchanted();
			}

			@Override
			public int getMaxStackSize() {
				return 1;
			}
		});
		// vm:18-28 builds 1+27+9 slots through uy.a(we), assigning consecutive menu indices.
		// 26.3 AbstractContainerMenu.addSlot:126-130 binds Slot.index and both sync caches.
		// Removing only slots[1] leaves the GUI packet index one ahead of list.get(index).
		// Reindex only the menu identity; Slot.getContainerSlot() must remain unchanged.
		for (int i = 0; i < menu.mite$slots().size(); i++) {
			menu.mite$slots().get(i).index = i;
		}
	}

	/**
	 * R196 {@code vm.b:236-266}：单槽语义——槽 0 为附魔槽，槽 1..36 为玩家背包（R196 的
	 * {@code a(var5, 1, 37, true)}）。现代 {@code quickMoveStack} 仍按双槽索引（{@code index == 1}
	 * 视为青金石槽、青金石条目移入槽 1）→ 整体按 R196 替换。
	 */
	@Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
	private void mite$r196QuickMove(Player player, int slotIndex, CallbackInfoReturnable<ItemStack> cir) {
		ItemStack clicked = ItemStack.EMPTY;
		Slot slot = ((MiteContainerMenuInvoker) (Object) this).mite$slots().get(slotIndex);

		if (slot != null && slot.hasItem()) {
			ItemStack stack = slot.getItem();
			clicked = stack.copy();

			if (slotIndex == 0) {
				if (!((MiteContainerMenuInvoker) (Object) this).mite$moveItemStackTo(stack, 1, 37, true)) {
					cir.setReturnValue(ItemStack.EMPTY);
					return;
				}
			} else {
				Slot enchantSlot = ((MiteContainerMenuInvoker) (Object) this).mite$slots().get(0);

				if (enchantSlot.hasItem() || !enchantSlot.mayPlace(stack)) {
					cir.setReturnValue(ItemStack.EMPTY);
					return;
				}

				ItemStack singleItem = stack.copyWithCount(1);
				stack.shrink(1);
				enchantSlot.setByPlayer(singleItem);
			}

			if (stack.isEmpty()) {
				slot.setByPlayer(ItemStack.EMPTY);
			} else {
				slot.setChanged();
			}

			if (stack.getCount() == clicked.getCount()) {
				cir.setReturnValue(ItemStack.EMPTY);
				return;
			}

			slot.onTake(player, stack);
		}

		cir.setReturnValue(clicked);
	}

	@Inject(method = "slotsChanged", at = @At("HEAD"), cancellable = true)
	private void mite$r196SlotsChanged(Container container, CallbackInfo ci) {
		if (container != this.enchantSlots) {
			return;
		}

		ItemStack stack = container.getItem(0);
		if (MiteEnchantTable.needsLegacyDisenchantRepair(stack)) {
			stack.set(DataComponents.ENCHANTMENTS, net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
		}

		if (!stack.isEmpty() && (stack.isEnchantable() || stack.is(Items.BOOK) || isSpecialInput(stack))) {
			// vm:134: one nextLong precedes all three costs; retain one continuous menu RNG.
			this.enchantmentSeed.set((int) this.random.nextLong());
			this.access.execute((level, pos) -> {
				boolean special = isSpecialInput(stack);
				boolean emeraldTable = level.getBlockState(pos).is(MiteBlocks.EMERALD_ENCHANTING_TABLE);
				int bookshelves = MiteEnchantTable.numAccessibleBookshelves(level, pos);
				int enchantability = MiteEnchantTable.enchantability(stack);

				for (int i = 0; i < 3; i++) {
					// R196 vm.calcEnchantmentLevelsForSlot:269-271：水瓶/未附魔金苹果固定 2 级。
					this.costs[i] = special ? 2
							: MiteEnchantTable.calcEnchantmentLevelsForSlot(this.random, i, bookshelves,
									enchantability, emeraldTable);
					this.enchantClue[i] = -1;
					this.levelClue[i] = -1;
				}

				// vm:129-149 does not select preview enchantments or consume clue RNG.
				((MiteContainerMenuInvoker) (Object) this).mite$broadcastChanges();
			});
		} else {
			for (int i = 0; i < 3; i++) {
				this.costs[i] = 0;
				this.enchantClue[i] = -1;
				this.levelClue[i] = -1;
			}
		}

		ci.cancel();
	}

	@Inject(method = "getEnchantmentList", at = @At("HEAD"), cancellable = true)
	private void mite$r196Selection(RegistryAccess access, ItemStack itemStack, int slot, int enchantmentCost,
			CallbackInfoReturnable<List<EnchantmentInstance>> cir) {
		List<MiteEnchantData.Entry> entries = MiteEnchantData.candidates(access, itemStack);

		List<MiteEnchantSelection.Candidate> candidates = new ArrayList<>(entries.size());
		Map<Integer, Holder<Enchantment>> byId = new HashMap<>();
		Map<Integer, String> idStrings = new HashMap<>();

		for (MiteEnchantData.Entry entry : entries) {
			candidates.add(entry.candidate());
			byId.put(entry.id(), entry.holder());
			idStrings.put(entry.id(), entry.r196Id());
		}

		List<MiteEnchantSelection.Selected> selected = MiteEnchantSelection.select(this.random, candidates,
				enchantmentCost, (chosenId, candidateId) -> MiteEnchantData.conflicts(idStrings.get(chosenId),
						idStrings.get(candidateId)));
		if (selected == null) {
			cir.setReturnValue(new ArrayList<>());
			return;
		}
		List<EnchantmentInstance> result = new ArrayList<>(selected.size());

		for (MiteEnchantSelection.Selected pick : selected) {
			result.add(new EnchantmentInstance(byId.get(pick.id()), pick.level()));
		}

		cir.setReturnValue(result);
	}

	@Inject(method = "clickMenuButton", at = @At("HEAD"), cancellable = true)
	private void mite$r196Enchant(Player player, int buttonId, CallbackInfoReturnable<Boolean> cir) {
		if (buttonId < 0 || buttonId >= 3) {
			cir.setReturnValue(false);
			return;
		}

		ItemStack item = this.enchantSlots.getItem(0);
		int experienceCost = MiteEnchantments.experienceCost(Math.max(this.costs[buttonId], 0));

		// R196 vm.a:158-168：水瓶 → 附魔之瓶；未附魔金苹果 → 附魔金苹果（固定 2 级花费）。
		if (isSpecialInput(item)) {
			if (this.costs[buttonId] == 2
					&& (player.totalExperience >= experienceCost || player.getAbilities().instabuild)) {
				this.access.execute((level, pos) -> {
					boolean water = isBottleOfWater(item);
					player.giveExperiencePoints(-experienceCost);
					this.enchantSlots.setItem(0,
							new ItemStack(water ? Items.EXPERIENCE_BOTTLE : Items.ENCHANTED_GOLDEN_APPLE));

					this.enchantSlots.setChanged();
				});
				cir.setReturnValue(true);
			} else {
				cir.setReturnValue(false);
			}
			return;
		}

		if (this.costs[buttonId] > 0 && !item.isEmpty()
				&& (player.totalExperience >= experienceCost || player.getAbilities().instabuild)) {
			this.access.execute((level, pos) -> {
				List<EnchantmentInstance> list = this.getEnchantmentList(level.registryAccess(), item, buttonId,
						this.costs[buttonId]);

				if (!list.isEmpty()) {
					player.giveExperiencePoints(-experienceCost);
					// R196 vm.a:170-189：附魔书（yc.aN→bY）只取列表中的**一条**（随机），其余物品应用全部。
					if (item.is(Items.BOOK)) {
						list = List.of(list.get(this.random.nextInt(list.size())));
					}

					ItemStack result = item;

					if (item.is(Items.BOOK)) {
						result = item.transmuteCopy(Items.ENCHANTED_BOOK);
						this.enchantSlots.setItem(0, result);
					}

					for (EnchantmentInstance ench : list) {
						result.enchant(ench.enchantment(), ench.level());
					}

					this.enchantSlots.setChanged();
				}
			});
			cir.setReturnValue(true);
		} else {
			cir.setReturnValue(false);
		}
	}

	/** R196 绿宝石附魔台（{@code aqz.enchantmentTableEmerald}）也能维持附魔容器（现代 {@code stillValid} 仅认原版台）。 */
	@Inject(method = "stillValid", at = @At("HEAD"), cancellable = true)
	private void mite$emeraldTableValid(Player player, CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(this.access.evaluate((level, pos) ->
				(level.getBlockState(pos).is(MiteBlocks.EMERALD_ENCHANTING_TABLE)
				|| level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.ENCHANTING_TABLE))
				&& player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0, true));
	}

	@Unique private boolean mite$closingWithEmptyCursor;

	/** Capture before AbstractContainerMenu.removed consumes a carried stack. */
	@Inject(method = "removed(Lnet/minecraft/world/entity/player/Player;)V", at = @At("HEAD"), require = 1)
	private void mite$rememberCloseCursor(Player player, CallbackInfo ci) {
		this.mite$closingWithEmptyCursor = ((EnchantmentMenu) (Object) this).getCarried().isEmpty();
	}

	/** vm:201-209: only the audited ordinary book close leaf; other slots retain host cleanup. */
	@WrapOperation(method = "lambda$removed$0(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/EnchantmentMenu;clearContainer(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/Container;)V"), require = 1)
	private void mite$dropOrdinaryBookOnClose(EnchantmentMenu menu, Player player, Container container,
			Operation<Void> original, Player closingPlayer, Level level, BlockPos pos) {
		if (player instanceof ServerPlayer serverPlayer && !level.isClientSide()
				&& serverPlayer.isAlive() && !serverPlayer.isRemoved() && !serverPlayer.hasDisconnected()
				&& !serverPlayer.getAbilities().instabuild && !serverPlayer.isSpectator()
				&& this.mite$closingWithEmptyCursor && container == this.enchantSlots
				&& container.getContainerSize() == 2 && container.getItem(1).isEmpty()
				&& level.getBlockState(pos).is(Blocks.ENCHANTING_TABLE)
				&& serverPlayer.getInventory().getFreeSlot() >= 0) {
			ItemStack input = container.getItem(0);
			if (input.is(Items.BOOK) && input.getCount() == 1 && !input.isEnchanted()) {
				ItemStack removed = container.removeItemNoUpdate(0);
				serverPlayer.drop(removed, false, Prediction.SERVER_ONLY);
			}
		}
		original.call(menu, player, container);
	}

	/** R196 {@code yp.isBottleOfWater}。 */
	private static boolean isBottleOfWater(ItemStack stack) {
		return stack.is(Items.POTION)
				&& stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER);
	}

	/** R196 {@code xy.isUnenchantedGoldenApple}（现代未附魔金苹果为独立物品 {@code golden_apple}）。 */
	private static boolean isUnenchantedGoldenApple(ItemStack stack) {
		return stack.is(Items.GOLDEN_APPLE);
	}

	/** R196 {@code vm} 的特殊输入（固定 2 级花费并映射产物）。 */
	private static boolean isSpecialInput(ItemStack stack) {
		return isBottleOfWater(stack) || isUnenchantedGoldenApple(stack);
	}
}
