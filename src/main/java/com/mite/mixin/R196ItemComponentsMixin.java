package com.mite.mixin;

import com.mite.content.MiteStackSizes;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * O-311（落点修正，GM javap 铁证）：`new ItemStack(...)` 走
 * {@code Holder$Reference.components()}，**从不**经过 {@code Item.components()} ⇒ 打在 Item 上的
 * 修改对实例无效。改在 `Holder$Reference.bindComponents` 上注入：绑定组件表时按物品 id 覆写
 * {@code MAX_STACK_SIZE}（只对 Item holder 生效）。
 *
 * <p>基线（R196）：方块 4（{@code aqz:320}）、物品 16（{@code yc:533}）、可损坏/不可堆叠保持 1
 * （{@code xj:22}），表命中优先 —— 见 {@link MiteStackSizes#ofId(Identifier, int, Item)}。
 *
 * <p>`bindComponents` 在注册完成后调用（key 已绑），因此这里可以安全解析 id 与查表。
 * **未游戏验证**。
 */
@Mixin(targets = "net.minecraft.core.Holder$Reference")
public abstract class R196ItemComponentsMixin {
	@Unique
	private static boolean mite$logged;

	@Unique
	private static int mite$patched;

	@ModifyVariable(method = "bindComponents", at = @At("HEAD"), argsOnly = true)
	private DataComponentMap mite$r196BindStackSize(DataComponentMap map) {
		Holder.Reference<?> self = (Holder.Reference<?>) (Object) this;

		// isBound() first: components can be bound before (or independently of) the value on non-item holders,
		// and value() throws when unbound.
		if (map == null || !self.isBound() || !(self.value() instanceof Item item)) {
			return map;
		}

		Identifier id = BuiltInRegistries.ITEM.getKey(item);

		if (id == null) {
			return map;
		}

		if (!mite$logged) {
			mite$logged = true;
			com.mite.MiteMod.LOGGER.info("[MITE] stack-size table mapped {} item ids", MiteStackSizes.mappedItemCount());
		}

		int current = map.getOrDefault(DataComponents.MAX_STACK_SIZE, 1);
		int patched = MiteStackSizes.ofId(id, current, item);

		// R196 木弓耐久 32（canonical wp:19）：现代 minecraft:bow 默认 384（Items.java:1624），
		// 由 MiteBows.r196MaxDamage 给出按 id 的覆盖值，非弓物品原样返回。
		int maxDamage = map.getOrDefault(DataComponents.MAX_DAMAGE, 0);
		int patchedMaxDamage = com.mite.content.MiteBows.r196MaxDamage(id, maxDamage);
		boolean damagePatch = maxDamage > 0 && patchedMaxDamage != maxDamage;

		boolean addIngestion = "minecraft".equals(id.getNamespace()) && switch (id.getPath()) {
			case "sugar", "wheat_seeds", "pumpkin_seeds", "melon_seeds", "nether_wart", "red_mushroom", "brown_mushroom" -> true;
			default -> false;
		};
		boolean repairPolicy = map.has(DataComponents.MAX_DAMAGE) && com.mite.content.MiteRepairMaterial.hasRepairPolicy(id);
		boolean rarityPatch = "minecraft".equals(id.getNamespace()) && "experience_bottle".equals(id.getPath())
				&& map.getOrDefault(DataComponents.RARITY, net.minecraft.world.item.Rarity.COMMON)
						!= net.minecraft.world.item.Rarity.COMMON;
		// A-416: R196 xq.java:10-24 has no pearl cooldown; modern Items.java:2108 sets useCooldown(1.0F).
		boolean pearlCooldown = "minecraft".equals(id.getNamespace()) && "ender_pearl".equals(id.getPath())
				&& map.has(DataComponents.USE_COOLDOWN);
		if (patched == current && !addIngestion && !repairPolicy && !damagePatch && !rarityPatch && !pearlCooldown) {
			return map;
		}

		mite$patched++;

		if (mite$patched == 1) {
			com.mite.MiteMod.LOGGER.info("[MITE] stack-size: first patched holder = {} (table entries = {})", id, MiteStackSizes.mappedItemCount());
		}

		var builder = DataComponentMap.builder().addAll(map).set(DataComponents.MAX_STACK_SIZE, patched);
		if (damagePatch) {
			builder.set(DataComponents.MAX_DAMAGE, patchedMaxDamage);
		}
		if (repairPolicy) {
			Identifier repairId = com.mite.content.MiteRepairMaterial.repairItem(id);
			builder.set(DataComponents.REPAIRABLE, repairId == null ? null :
					new net.minecraft.world.item.enchantment.Repairable(net.minecraft.core.HolderSet.direct(
							BuiltInRegistries.ITEM.getValue(repairId).builtInRegistryHolder())));
		}
		if (addIngestion) {
			var food = com.mite.food.MiteFoodValues.get(id);
			builder.set(DataComponents.FOOD, new net.minecraft.world.food.FoodProperties.Builder()
					.nutrition(food.nutrition()).saturationModifier(0.0F).build());
			builder.set(DataComponents.CONSUMABLE, net.minecraft.world.item.component.Consumable.builder().build());
		}
		if (rarityPatch) {
			builder.set(DataComponents.RARITY, net.minecraft.world.item.Rarity.COMMON);
		}
		if (pearlCooldown) {
			builder.set(DataComponents.USE_COOLDOWN, null);
		}
		return builder.build();
	}
}
