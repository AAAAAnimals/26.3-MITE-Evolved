package com.mite.mixin;

import com.mite.content.MiteLongdead;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 亡骨（{@code EntityLongdead extends tr}）的装备与类型分支。
 *
 * <ul>
 *   <li>{@code tr.getRandomSkeletonType:202-208}：下界恒 1；否则 {@code nextFloat() < (isLongdead() ? 0.5 : 0.25)}
 *       → 2（近战），否则 0（弓）。端口 vanilla 骷髅即 R196 亡骨 → 0.5。</li>
 *   <li>{@code EntityLongdead.addRandomWeapon:50-52}：类型 2 → 远古金属剑，否则远古金属弓。</li>
 *   <li>{@code EntityLongdead.addRandomEquipment:55-61}：远古金属**链甲**靴/腿/胸/头。</li>
 *   <li>{@code EntityLongdead:5-7}：护甲掉落概率 ×0.25（现代默认 {@code 0.085}）。</li>
 *   <li>{@code tr.a(oi):214-218}（下界型 1）：石剑（poor）、无装备。</li>
 * </ul>
 *
 * <p>现代 {@code AbstractSkeleton} 已有 {@code bowGoal}/{@code meleeGoal}，由 {@code reassessWeaponGoal}
 * 按手持物自动切换（{@code AbstractSkeleton:55-68/122/132}）→ 类型 2 换剑后自动走近战。
 *
 * <p><b>登记（未完成）</b>：类型 1（下界）在 R196 会 {@code setSkeletonType(1)}（现代为独立
 * {@code WitherSkeleton} 类，端口未在此映射）；{@code randomizeForMob}（R196 随机耐久/品质）以裸物品近似；
 * 类型 2 的 {@code this.a(2)} 元数据（现代无等价）未设；骨王族覆写 {@code populateDefaultEquipmentSlots}
 * 故不受本 mixin 影响（正确）。
 */
@Mixin(AbstractSkeleton.class)
public abstract class R196LongdeadEquipmentMixin {
	@Inject(method = "populateDefaultEquipmentSlots", at = @At("HEAD"), cancellable = true)
	private void mite$r196LongdeadEquipment(RandomSource random, DifficultyInstance difficulty, CallbackInfo ci) {
		AbstractSkeleton self = (AbstractSkeleton) (Object) this;

		// 仅 R196 亡骨（EntityLongdead，端口 MiteLongdead）走本路径；普通骷髅 {@code tr} 由
		// R196SkeletonEquipmentMixin 处理。
		if (!(self instanceof MiteLongdead)) {
			return;
		}

		com.mite.content.MiteSkeletonTypeHolder holder = (com.mite.content.MiteSkeletonTypeHolder) self;

		if (holder.mite$getSkeletonType() < 0) {
			holder.mite$setSkeletonType(self.level().dimension() == Level.NETHER ? 1
					: (random.nextFloat() < 0.5F ? 2 : 0));
		}

		int type = holder.mite$getSkeletonType();

		if (type == 1) {
			// R196 tr.a(oi):214-218：下界型 = yc.s = swordIron（铁剑，poor）——canonical `yc.java:23`；原写
			// STONE_SWORD 系误译（R196 无石剑，dump 名称探针「石剑」0 命中）。不调用 addRandomEquipment。
			ItemStack sword = new ItemStack(Items.IRON_SWORD);
			com.mite.content.MiteQuality.set(sword, com.mite.content.MiteQuality.POOR); // R196 setQuality(EnumQuality.poor)
			sword = com.mite.content.MiteMobEquipment.randomizeForMob(self, sword, false); // R196 randomizeForMob(this, false)
			self.setItemSlot(EquipmentSlot.MAINHAND, sword);
		} else {
			Item weapon = mite$longdeadItem(type == 2 ? "mite:ancient_metal_sword" : "mite:ancient_metal_bow");

			if (weapon != null) {
				ItemStack weaponStack = new ItemStack(weapon);
				weaponStack = com.mite.content.MiteMobEquipment.randomizeForMob(self, weaponStack, true); // R196 randomizeForMob(this, true)
				self.setItemSlot(EquipmentSlot.MAINHAND, weaponStack);
			}

			if (self instanceof com.mite.content.MiteLongdeadGuardian guardian) {
				guardian.prepareStowedDagger();
			}

			mite$armor(self, EquipmentSlot.FEET, "mite:ancient_metal_boots_chain");
			mite$armor(self, EquipmentSlot.LEGS, "mite:ancient_metal_leggings_chain");
			mite$armor(self, EquipmentSlot.CHEST, "mite:ancient_metal_chestplate_chain");
			mite$armor(self, EquipmentSlot.HEAD, "mite:ancient_metal_helmet_chain");
		}

		ci.cancel();
	}

	private static void mite$armor(AbstractSkeleton self, EquipmentSlot slot, String id) {
		Item armor = mite$longdeadItem(id);

		if (armor != null) {
			ItemStack stack = new ItemStack(armor);
			stack = com.mite.content.MiteMobEquipment.randomizeForMob(self, stack, true); // R196 randomizeForMob(this, true)
			self.setItemSlot(slot, stack);
		}
	}

	/**
	 * 2026-10-14：原名 {@code mite$item}，与 {@link R196SkeletonEquipmentMixin} 的**同名 helper** 冲突
	 * （二者都 {@code @Mixin(AbstractSkeleton.class)}）⇒ Mixin `Method overwrite conflict ... Skipping` 会**跳过其中一个**。
	 * 两处实现**逐字等价**（行为无损），为消除隐患**改名**为唯一名 + {@code @Unique}。
	 */
	@Unique
	private static Item mite$longdeadItem(String id) {
		return BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElse(null);
	}
}
