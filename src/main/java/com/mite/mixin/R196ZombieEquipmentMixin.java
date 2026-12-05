package com.mite.mixin;

import java.util.ArrayList;
import java.util.List;

import com.mite.content.MiteGhoul;
import com.mite.content.MiteMobArmor;
import com.mite.content.MiteMobEquipment;
import com.mite.content.MiteQuality;
import com.mite.content.MiteRevenant;
import com.mite.content.MiteWight;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 僵尸 {@code tw.addRandomWeapon:168-198} + {@code addRandomEquipment:200-203}（= {@code addRandomWeapon + bw()}）；
 * 僵尸猪人 {@code tn.addRandomEquipment:165-169}（金武器族，无护甲）。
 *
 * <pre>
 * tw.addRandomWeapon:168-198
 * if (rand.nextFloat() &lt; (isVillager() ? 0.2F : 0.05F)) {
 *    items = { wooden_shovel 1, rusted_iron_shovel 2 };
 *    if (day &gt;= 10 &amp;&amp; !tournament) items += { rusted_iron_hatchet 1 };
 *    if (isVillager()) { items += { rusted_iron_shears 1, rusted_iron_scythe 1 };
 *                        if (day &gt;= 10) items += { rusted_iron_hoe 1, rusted_iron_mattock 1 };
 *                        if (day &gt;= 20 &amp;&amp; !tournament) items += { rusted_iron_pickaxe 1 }; }
 *    else              { items += { wood_cudgel 1, wood_club 1, rusted_iron_sword 1, rusted_iron_dagger 1 }; }
 *    entry = mi.a(rand, items);                       // 一次 nextInt(Σweight)
 *    setHeldItemStack(new ye(entry.item).randomizeForMob(this, true));
 * }
 * bw();                                                // 随机护甲（MiteMobArmor）
 *
 * tn.addRandomEquipment:165-169（僵尸猪人）
 * yc[] items = { gold_sword, gold_sword, battleAxeGold, gold_pickaxe };
 * setHeldItemStack(new ye(items[rand.nextInt(4)]).setQuality(poor).randomizeForMob(this, false));   // 不附魔
 * </pre>
 *
 * <p>端口 MITE 僵尸族（{@code MiteGhoul}/{@code MiteRevenant}/{@code MiteWight}）非 R196 {@code tw} → 跳过。
 * 现代 {@code ZombifiedPiglin extends Zombie}，但它覆写 {@code populateDefaultEquipmentSlots}；该覆写由
 * {@code R196ZombifiedPiglinEquipmentMixin} 单独接管。
 */
@Mixin(Zombie.class)
public abstract class R196ZombieEquipmentMixin {
	/** tw.addRandomEquipment/ye.randomizeForMob already perform the canonical enchantment decision. */
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "finalizeSpawn", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/monster/zombie/Zombie;populateDefaultEquipmentEnchantments(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/DifficultyInstance;)V"))
	private void mite$skipModernZombieEnchantments(Zombie mob, net.minecraft.world.level.ServerLevelAccessor level,
			RandomSource random, DifficultyInstance difficulty,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
		if (mob.getType() != net.minecraft.world.entity.EntityTypes.ZOMBIE && !(mob instanceof ZombieVillager)
				&& !(mob instanceof ZombifiedPiglin) && !(mob instanceof MiteRevenant)) {
			original.call(mob, level, random, difficulty);
		}
	}

	@Inject(method = "populateDefaultEquipmentSlots", at = @At("HEAD"), cancellable = true)
	private void mite$r196ZombieEquipment(RandomSource random, DifficultyInstance difficulty, CallbackInfo ci) {
		Zombie self = (Zombie) (Object) this;

		if (self instanceof MiteGhoul || self instanceof MiteRevenant || self instanceof MiteWight) {
			return;
		}

		// R196 tn.addRandomEquipment:165-169：僵尸猪人只拿金色武器族（剑×2、战斧、镐），poor 品质、不附魔、不穿甲。
		if (self instanceof ZombifiedPiglin) {
			Item[] pigItems = {
					mite$item("minecraft:golden_sword"),
					mite$item("minecraft:golden_sword"),
					mite$item("mite:gold_battleaxe"),
					mite$item("minecraft:golden_pickaxe")
			};
			Item chosen = pigItems[random.nextInt(pigItems.length)];

			if (chosen != null) {
				ItemStack stack = new ItemStack(chosen);
				MiteQuality.set(stack, MiteQuality.POOR); // R196 setQuality(EnumQuality.poor)
				stack = MiteMobEquipment.randomizeForMob(self, stack, false);
				self.setItemSlot(EquipmentSlot.MAINHAND, stack);
			}

			ci.cancel();
			return;
		}

		boolean villager = self instanceof ZombieVillager;
		long day = com.mite.content.MiteWorldAchievements.dayOfWorld(self.level());

		if (random.nextFloat() < (villager ? 0.2F : 0.05F)) {
			List<Item> items = new ArrayList<>();
			List<Integer> weights = new ArrayList<>();
			mite$add(items, weights, "mite:wood_shovel", 1);
			mite$add(items, weights, "mite:rusted_iron_shovel", 2);

			if (day >= 10) {
				mite$add(items, weights, "mite:rusted_iron_hatchet", 1);
			}

			if (villager) {
				mite$add(items, weights, "mite:rusted_iron_shears", 1);
				mite$add(items, weights, "mite:rusted_iron_scythe", 1);

				if (day >= 10) {
					mite$add(items, weights, "mite:rusted_iron_hoe", 1);
					mite$add(items, weights, "mite:rusted_iron_mattock", 1);
				}

				if (day >= 20) {
					mite$add(items, weights, "mite:rusted_iron_pickaxe", 1);
				}
			} else {
				mite$add(items, weights, "mite:wood_cudgel", 1);
				mite$add(items, weights, "mite:wood_club", 1);
				mite$add(items, weights, "mite:rusted_iron_sword", 1);
				mite$add(items, weights, "mite:rusted_iron_dagger", 1);
			}

			int total = 0;

			for (int weight : weights) {
				total += weight;
			}

			int roll = random.nextInt(total);

			for (int i = 0; i < items.size(); i++) {
				roll -= weights.get(i);

				if (roll < 0) {
					Item chosen = items.get(i);

					if (chosen != null) {
						ItemStack stack = new ItemStack(chosen);
						stack = MiteMobEquipment.randomizeForMob(self, stack, true);
						self.setItemSlot(EquipmentSlot.MAINHAND, stack);
					}

					break;
				}
			}
		}

		MiteMobArmor.addRandomArmor(self); // R196 tw.addRandomEquipment:202

		ci.cancel();
	}


	/** 追加候选（R196 {@code RandomItemListEntry}；缺失物品按 0 权重跳过，保持一次 {@code nextInt} 的随机流）。 */
	private static void mite$add(List<Item> items, List<Integer> weights, String id, int weight) {
		Item item = mite$item(id);
		items.add(item);
		weights.add(item == null ? 0 : weight);
	}

	private static Item mite$item(String id) {
		return BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElse(null);
	}
}
