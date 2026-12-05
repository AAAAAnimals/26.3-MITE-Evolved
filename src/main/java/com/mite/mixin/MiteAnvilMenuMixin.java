package com.mite.mixin;

import com.mite.content.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 va:51-254 and vc:28-67. The existing synchronized cost slot carries repair_fail_condition. */
@Mixin(AnvilMenu.class)
public abstract class MiteAnvilMenuMixin extends net.minecraft.world.inventory.ItemCombinerMenu {
	protected MiteAnvilMenuMixin(net.minecraft.world.inventory.MenuType<?> type, int id,
			net.minecraft.world.entity.player.Inventory inventory, ContainerLevelAccess access,
			net.minecraft.world.inventory.ItemCombinerMenuSlotDefinition slots) {
		super(type, id, inventory, access, slots);
	}

	@Shadow @Final private DataSlot cost;
	@Shadow private int repairItemCountCost;
	@Shadow private String itemName;
	@Unique private boolean mite$repairingByConsumable;
	@Unique private boolean mite$creatingResult;
	@Unique private boolean mite$refreshingResult;
	@Unique private ItemStack mite$quickMoveResult = ItemStack.EMPTY;

	/** A-336 / va:354-360: recompute before the server's periodic menu broadcast, without recursion. */
	@Override
	public void broadcastChanges() {
		if (this.mite$refreshingResult) return;
		Player player = ((MiteItemCombinerMenuAccessor) (Object) this).mite$player();
		if (!this.mite$creatingResult && !player.level().isClientSide()) {
			this.mite$refreshingResult = true;
			try {
				((AnvilMenu) (Object) this).createResult();
			} finally {
				this.mite$refreshingResult = false;
			}
		}
		super.broadcastChanges();
	}

	@com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod(method = "createResult")
	private void mite$r196ResultFrame(com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
		boolean previous = this.mite$creatingResult;
		this.mite$creatingResult = true;
		try {
			original.call();
		} finally {
			this.mite$creatingResult = previous;
		}
	}

	/** A-337: host quickMoveStack empties the source before onTake; preserve the actual taken item's data. */
	@Override
	public ItemStack quickMoveStack(Player player, int slotIndex) {
		ItemStack previous = this.mite$quickMoveResult;
		this.mite$quickMoveResult = slotIndex == this.getResultSlot()
				? ((MiteItemCombinerMenuAccessor) (Object) this).mite$resultSlots().getItem(0).copy() : ItemStack.EMPTY;
		try {
			return super.quickMoveStack(player, slotIndex);
		} finally {
			this.mite$quickMoveResult = previous;
		}
	}

	/** va.a:282-285: preserve W05's block+tile and inclusive radius gate. */
	@Override
	public boolean stillValid(Player player) {
		return ((MiteItemCombinerMenuAccessor) (Object) this).mite$access().evaluate((level, pos) ->
				level.getBlockState(pos).getBlock() instanceof MiteAnvilBlock
				&& level.getBlockEntity(pos) instanceof MiteAnvilBlockEntity
				&& player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) <= 64.0D, true);
	}

	/** va.e:114-254: one ordered decision tree, no host tax, bonus or enchantment merge. */
	@Inject(method = "createResult", at = @At("HEAD"), cancellable = true)
	private void mite$r196CreateResult(CallbackInfo ci) {
		ci.cancel();
		MiteItemCombinerMenuAccessor menu = (MiteItemCombinerMenuAccessor) (Object) this;
		ItemStack input = menu.mite$inputSlots().getItem(0);
		ItemStack addition = menu.mite$inputSlots().getItem(1);
		this.cost.set(0);
		this.repairItemCountCost = 0;
		this.mite$repairingByConsumable = false;
		if (input.isEmpty()) {
			menu.mite$resultSlots().setItem(0, ItemStack.EMPTY);
			return;
		}

		boolean combination = mite$sameRepairIdentity(input, addition) && input.isDamaged()
				&& !mite$hasEnchantments(addition);
		if (combination && !mite$hasEnchantments(input) && !mite$hasEnchantments(addition)
				&& (!input.isDamaged() || !addition.isDamaged())) combination = false;
		boolean consumable = input.isDamaged() && MiteRepairCost.repairCost(input) > 0
				&& input.isValidRepairItem(addition);
		boolean repairing = combination || consumable;
		int fail = 0;
		if (repairing) {
			// va:70-89: combination checks the first item's material; consumable checks the second.
			int hardness = MiteRepairMaterial.metalDurability(consumable ? addition : input);
			if (hardness > 0 && menu.mite$access().evaluate((level, pos) ->
					level.getBlockState(pos).getBlock() instanceof MiteAnvilBlock anvil
					&& hardness > anvil.metalDurability(), false)) fail = 2;
			Player player = menu.mite$player();
			if (player.level() instanceof net.minecraft.server.level.ServerLevel server
					&& player instanceof com.mite.player.MitePlayerData data) {
				boolean skills = MiteSkillSettings.of(server).skillsEnabled();
				int[] applicable = MiteSkillsets.repairSkillsetFor(input);
				MiteQuality quality = MiteQuality.of(input);
				boolean tooHigh = MiteItemQuality.hasQuality(input) && quality != null
						&& quality.isHigherThan(MiteCraftingQuality.getMaxCraftingQuality(data, skills,
								player.totalExperience, MiteLevel.experienceLevel(player),
								MiteCraftingDifficulty.lowestCraftingDifficultyToProduce(input),
								MiteItemQuality.maxQuality(input), applicable));
				if (tooHigh) {
					if (fail == 0) fail = 1;
				} else if (skills && applicable != null && !MiteCraftingQuality.hasAnyOfTheseSkillsets(data, applicable)) {
					combination = consumable = repairing = false;
				}
			}
		}
		this.cost.set(fail);

		ItemEnchantments stored = addition.get(DataComponents.STORED_ENCHANTMENTS);
		boolean enchanting = (input.isEnchantable() || MiteEnchantTable.needsLegacyDisenchantRepair(input))
				&& !mite$hasEnchantments(input) && addition.is(Items.ENCHANTED_BOOK)
				&& stored != null && stored.keySet().stream().anyMatch(holder -> {
					String id = MiteEnchantData.idOf(menu.mite$player().level().registryAccess(), holder);
					return id != null && MiteEnchantData.canEnchant(id, input);
				});
		var bottle = MiteMisc.ITEMS.get("bottle_of_disenchanting");
		boolean disenchanting = mite$hasEnchantments(input) && bottle != null && addition.is(bottle);
		String name = this.itemName == null ? "" : this.itemName;
		boolean renaming = (!name.isBlank() || input.has(DataComponents.CUSTOM_NAME))
				&& !name.equals(input.getHoverName().getString())
				&& (addition.isEmpty() || repairing || enchanting || disenchanting);
		if (!repairing && !enchanting && !disenchanting && !renaming) {
			menu.mite$resultSlots().setItem(0, ItemStack.EMPTY);
			return;
		}
		ItemStack result = input.copy();
		if (repairing) {
			if (!consumable) {
				int max = input.getMaxDamage();
				int durability = (max - input.getDamageValue()) + (max - addition.getDamageValue());
				if (durability > max) durability = max;
				result.setDamageValue(max - durability);
			} else {
				int quantum = result.getMaxDamage() / MiteRepairCost.repairCost(result);
				int amount = Math.min(result.getDamageValue(), quantum);
				if (amount <= 0) {
					menu.mite$resultSlots().setItem(0, ItemStack.EMPTY);
					return;
				}
				int initial = amount;
				int count = 0;
				for (; amount > 0 && amount == initial && count < addition.getCount(); count++) {
					result.setDamageValue(result.getDamageValue() - amount);
					amount = Math.min(result.getDamageValue(), quantum);
				}
				this.repairItemCountCost = count;
				this.mite$repairingByConsumable = true;
			}
		} else if (enchanting) {
			ItemEnchantments.Mutable enchants = new ItemEnchantments.Mutable(
					result.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
			for (var entry : stored.entrySet()) {
				var holder = entry.getKey();
				String id = MiteEnchantData.idOf(menu.mite$player().level().registryAccess(), holder);
				int old = enchants.getLevel(holder);
				int next = entry.getIntValue();
				next = old == next ? next + 1 : Math.max(next, old);
				if (id != null && MiteEnchantData.canEnchant(id, input))
					enchants.set(holder, Math.min(next, MiteEnchantData.numLevels(id, holder.value().getMaxLevel())));
			}
			result.set(DataComponents.ENCHANTMENTS, enchants.toImmutable());
		} else if (disenchanting) {
			result.set(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
		}
		if (name.isBlank()) {
			if (input.has(DataComponents.CUSTOM_NAME)) result.remove(DataComponents.CUSTOM_NAME);
		} else if (!name.equals(input.getHoverName().getString()) && MiteRenamable.isRenamable(result)) {
			result.set(DataComponents.CUSTOM_NAME, Component.literal(name));
		}
		menu.mite$resultSlots().setItem(0, result);
		this.broadcastChanges();
	}

	@Unique private static boolean mite$hasEnchantments(ItemStack stack) {
		return !stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).isEmpty();
	}

	/** ye:463-497: tags and damage ignored, quality/subtype/artifact identity retained. */
	@Unique private static boolean mite$sameRepairIdentity(ItemStack first, ItemStack second) {
		if (first.isEmpty() || second.isEmpty() || !first.is(second.getItem()) || MiteQuality.of(first) != MiteQuality.of(second)) return false;
		var a = first.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
		var b = second.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
		return a.getIntOr("subtype", 0) == b.getIntOr("subtype", 0)
				&& a.getBooleanOr("is_artifact", false) == b.getBooleanOr("is_artifact", false);
	}

	/** uy:103-108 blocks all result-slot extraction routes while retaining the visible result. */
	@Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
	private void mite$r196MayPickup(Player player, boolean hasItem, CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(hasItem && this.cost.get() == 0);
	}

	/** vc:28-67: wear before clearing first, consume exact second count, then semantic anvil event. */
	@Inject(method = "onTake", at = @At("HEAD"), cancellable = true)
	private void mite$r196OnTake(Player player, ItemStack carried, CallbackInfo ci) {
		ci.cancel();
		ItemStack taken = carried.isEmpty() ? this.mite$quickMoveResult : carried;
		if (this.cost.get() != 0 || taken == null || taken.isEmpty()) return;
		MiteItemCombinerMenuAccessor menu = (MiteItemCombinerMenuAccessor) (Object) this;
		int count = this.repairItemCountCost;
		ItemStack input = menu.mite$inputSlots().getItem(0);
		if (this.mite$repairingByConsumable && !player.level().isClientSide()) {
			int damage = MiteAnvilDamage.repairDamage(taken, input.getDamageValue() - taken.getDamageValue());
			menu.mite$access().execute((level, pos) -> {
				if (level instanceof net.minecraft.server.level.ServerLevel server) MiteAnvilBlockEntity.addDamage(server, pos, damage);
			});
		}
		menu.mite$inputSlots().setItem(0, ItemStack.EMPTY);
		ItemStack addition = menu.mite$inputSlots().getItem(1);
		if (count > 0 && !addition.isEmpty() && addition.getCount() > count) {
			addition.shrink(count);
			menu.mite$inputSlots().setItem(1, addition);
		} else menu.mite$inputSlots().setItem(1, ItemStack.EMPTY);
		menu.mite$access().execute((level, pos) -> {
			if (!level.isClientSide()) level.levelEvent(1030, pos, 0);
		});
	}

	/** Preserve W05's filter-before-length-before-trim and separate client/server limits. */
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "setItemName", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/inventory/AnvilMenu;validateName(Ljava/lang/String;)Ljava/lang/String;"))
	private String mite$r196NameLengthAndTrim(String name,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<String> original) {
		String filtered = net.minecraft.util.StringUtil.filterText(name);
		boolean client = ((MiteItemCombinerMenuAccessor) (Object) this).mite$player().level().isClientSide();
		return filtered.length() <= (client ? 40 : 30) ? filtered.trim() : null;
	}

	@Inject(method = "setItemName", at = @At("HEAD"), cancellable = true)
	private void mite$r196CannotRename(String name, CallbackInfoReturnable<Boolean> cir) {
		ItemStack input = ((MiteItemCombinerMenuAccessor) (Object) this).mite$inputSlots().getItem(0);
		if (!MiteRenamable.isRenamable(input)) cir.setReturnValue(false);
	}

	/** A493: only the canonical dirt/book rejection leaf; all other admission remains host-defined. */
	@ModifyArg(
			method = "createInputSlotDefinitions()Lnet/minecraft/world/inventory/ItemCombinerMenuSlotDefinition;",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/ItemCombinerMenuSlotDefinition$Builder;withSlot(IIILjava/util/function/Predicate;)Lnet/minecraft/world/inventory/ItemCombinerMenuSlotDefinition$Builder;", ordinal = 1),
			index = 3, require = 1)
	private static java.util.function.Predicate<ItemStack> mite$r196SecondInputFinding(
			java.util.function.Predicate<ItemStack> original) {
		return stack -> original.test(stack) && !stack.is(Items.DIRT) && !stack.is(Items.BOOK);
	}
}
