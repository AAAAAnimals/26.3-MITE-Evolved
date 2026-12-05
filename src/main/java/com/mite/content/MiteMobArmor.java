package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * R196 生物随机护甲（{@code og.bw():1001-1040}）+ 装备随机附魔用的 tension（{@code abw.I:5506-5520}）。
 *
 * <pre>
 * bw():
 *   if (rand.nextFloat() < 0.15F * world.I(x,y,z)) {
 *      int tier = rand.nextInt(2);
 *      float skip = difficulty == hard ? 0.1F : 0.25F;
 *      if (rand.nextFloat() < 0.095F) tier++;
 *      if (rand.nextFloat() < 0.095F) tier++;
 *      if (rand.nextFloat() < 0.095F) tier++;
 *      for (int slot = 3; slot &gt;= 0; slot--) {
 *         if (slot &lt; 3 && rand.nextFloat() &lt; skip) break;
 *         if (this.o(slot) == null) { var5 = a(slot + 1, tier); if (var5 != null) equip(...randomizeForMob(this, true)); }
 *      }
 *   }
 *
 * I(x,y,z):
 *   float t = 0; boolean hard = difficulty == 3;
 *   if (chunk loaded) {
 *      t += clamp(chunk.getInhabitedTime() / 3600000.0F, 0, 1) * (hard ? 1.0 : 0.75);
 *      t += moonBrightness * 0.25F;
 *   }
 *   if (difficulty &lt; 2) t *= difficulty / 2.0F;
 *   return clamp(t, 0, hard ? 1.5 : 1.0);
 * </pre>
 *
 * <p>{@code a(position, tier):1054-1107}：tier 0 皮革 / 1 锈铁链 / 2 铜链 / 3 锈铁 / 4 铜。
 * {@code chunk.getInhabitedTime()} = R196 {@code adr.q}（NBT "InhabitedTime"）；月相表
 * {@code aei.a = {1.0,0.75,0.5,0.25,0.0,0.25,0.5,0.75}} = 现代 {@code ServerLevel.getMoonBrightness}。
 */
public final class MiteMobArmor {
	private MiteMobArmor() {
	}

	/** R196 {@code og.bw()}。 */
	public static void addRandomArmor(Mob self) {
		float tension = tension(self);

		if (self.getRandom().nextFloat() >= 0.15F * tension) {
			return;
		}

		boolean hard = self.level().getDifficulty() == Difficulty.HARD;
		float skip = hard ? 0.1F : 0.25F;
		int tier = self.getRandom().nextInt(2);

		if (self.getRandom().nextFloat() < 0.095F) {
			tier++;
		}

		if (self.getRandom().nextFloat() < 0.095F) {
			tier++;
		}

		if (self.getRandom().nextFloat() < 0.095F) {
			tier++;
		}

		EquipmentSlot[] slots = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};

		for (int index = 3; index >= 0; index--) {
			if (index < 3 && self.getRandom().nextFloat() < skip) {
				break;
			}

			EquipmentSlot slot = slots[index];

			if (!self.getItemBySlot(slot).isEmpty()) {
				continue;
			}

			Item armor = armorFor(index + 1, tier);

			if (armor != null) {
				ItemStack stack = new ItemStack(armor);
				stack = MiteMobEquipment.randomizeForMob(self, stack, true);
				self.setItemSlot(slot, stack);
			}
		}
	}

	/** R196 {@code abw.I(x,y,z)}（tension）。 */
	public static float tension(Mob self) {
		if (!(self.level() instanceof ServerLevel level)) {
			return 0.0F;
		}

		boolean hard = level.getDifficulty() == Difficulty.HARD;
		float value = 0.0F;
		BlockPos pos = self.blockPosition();

		if (level.hasChunkAt(pos)) {
			long inhabitedTime = level.getChunk(pos).getInhabitedTime();
			value += Mth.clamp(inhabitedTime / 3600000.0F, 0.0F, 1.0F) * (hard ? 1.0F : 0.75F);
			// abw.x() is raw aei.a[phase], not the decorated blood/blue/weather brightness.
			float[] rawMoon = {1.0F, 0.75F, 0.5F, 0.25F, 0.0F, 0.25F, 0.5F, 0.75F};
			value += rawMoon[Math.floorMod(MiteMoon.phase(level.getOverworldClockTime()), 8)] * 0.25F;
		}

		int difficulty = level.getDifficulty().getId();

		if (difficulty < 2) {
			value *= difficulty / 2.0F;
		}

		return Mth.clamp(value, 0.0F, hard ? 1.5F : 1.0F);
	}

	/** R196 {@code og.a(position, tier):1054-1107}。 */
	private static Item armorFor(int position, int tier) {
		String id = switch (position) {
			case 4 -> switch (tier) {
				case 0 -> "minecraft:leather_helmet";
				case 1 -> "mite:rusted_iron_helmet_chain";
				case 2 -> "mite:copper_helmet_chain";
				case 3 -> "mite:rusted_iron_helmet";
				case 4 -> "mite:copper_helmet";
				default -> null;
			};
			case 3 -> switch (tier) {
				case 0 -> "minecraft:leather_chestplate";
				case 1 -> "mite:rusted_iron_chestplate_chain";
				case 2 -> "mite:copper_chestplate_chain";
				case 3 -> "mite:rusted_iron_chestplate";
				case 4 -> "mite:copper_chestplate";
				default -> null;
			};
			case 2 -> switch (tier) {
				case 0 -> "minecraft:leather_leggings";
				case 1 -> "mite:rusted_iron_leggings_chain";
				case 2 -> "mite:copper_leggings_chain";
				case 3 -> "mite:rusted_iron_leggings";
				case 4 -> "mite:copper_leggings";
				default -> null;
			};
			case 1 -> switch (tier) {
				case 0 -> "minecraft:leather_boots";
				case 1 -> "mite:rusted_iron_boots_chain";
				case 2 -> "mite:copper_boots_chain";
				case 3 -> "mite:rusted_iron_boots";
				case 4 -> "mite:copper_boots";
				default -> null;
			};
			default -> null;
		};

		return id == null ? null : BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElse(null);
	}
}
