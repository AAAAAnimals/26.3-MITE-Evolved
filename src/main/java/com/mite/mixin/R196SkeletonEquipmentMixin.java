package com.mite.mixin;

import com.mite.content.MiteLongdead;
import com.mite.content.MiteMobEquipment;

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
 * R196 普通骷髅 {@code tr} 的武器/类型（{@code EntityLongdead} 由 {@link R196LongdeadEquipmentMixin} 处理）。
 *
 * <ul>
 *   <li>{@code tr.getRandomSkeletonType:202-208}：下界恒 1；否则 {@code nextFloat() < 0.25} → 2（近战），否则 0（弓）。</li>
 *   <li>{@code tr.addRandomWeapon:185-197}：
 *       类型 2 且 {@code nextInt(20)==0} 且世界天数 ≥10 → 世界天数 ≥20 且 {@code !nextBoolean()} ? 锈铁剑 : 锈铁匕首
 *       （{@code randomizeForMob(this, false)}）；否则 {@code bV()==2 ? 木棍(clubWood) : 弓(yc.m)}（{@code randomizeForMob(this, true)}）。</li>
 *   <li>{@code tr.a(oi):214-218}（下界型 1）：石剑（poor）、无装备。</li>
 *   <li>{@code tr.addRandomEquipment:197-200} = {@code addRandomWeapon() + bw()}；{@code og.bw():1001-1040}
 *       随机护甲依赖 {@code world.I} tension 与材质层级 → 未接（登记）。</li>
 * </ul>
 */
@Mixin(AbstractSkeleton.class)
public abstract class R196SkeletonEquipmentMixin {
	/** tr.addRandomEquipment uses randomizeForMob once; suppress the host's second provider pass. */
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "finalizeSpawn", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/monster/skeleton/AbstractSkeleton;populateDefaultEquipmentEnchantments(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/DifficultyInstance;)V"))
	private void mite$skipModernSkeletonEnchantments(AbstractSkeleton mob, net.minecraft.world.level.ServerLevelAccessor level,
			RandomSource random, DifficultyInstance difficulty,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
		if (!com.mite.content.MiteEntityIdentity.isR196Tr(mob)) original.call(mob, level, random, difficulty);
	}

	@Inject(method = "populateDefaultEquipmentSlots", at = @At("HEAD"), cancellable = true)
	private void mite$r196TrEquipment(RandomSource random, DifficultyInstance difficulty, CallbackInfo ci) {
		AbstractSkeleton self = (AbstractSkeleton) (Object) this;
		// tr uses this.ab throughout; the host parameter comes from the level's spawn RNG.
		random = self.getRandom();

		if (self instanceof MiteLongdead) {
			return; // 亡骨由 R196LongdeadEquipmentMixin 处理
		}

		// canonical 装备表 = **{@code tr.java}**（`bV()`/`addRandomWeapon`）⇒ **tr 专属** ⇒ 收紧为 R196 `tr`
		//（`MiteEntityIdentity.isR196Tr` = `instanceof Skeleton`），排除现代独有骨架（wither_skeleton/stray/bogged）
		//（挂点仍为 `AbstractSkeleton`：目标方法 `populateDefaultEquipmentSlots` 声明于该类）。
		if (!com.mite.content.MiteEntityIdentity.isR196Tr(self)) {
			return;
		}

		com.mite.content.MiteSkeletonTypeHolder holder = (com.mite.content.MiteSkeletonTypeHolder) self;

		if (holder.mite$getSkeletonType() < 0) {
			holder.mite$setSkeletonType(self.level().dimension() == Level.NETHER ? 1
					: (random.nextFloat() < 0.25F ? 2 : 0));
		}

		int type = holder.mite$getSkeletonType();

		if (type == 1) {
			// R196 tr.a(oi):214-218（下界型 1）：主手 = yc.s = swordIron（铁剑，poor）——canonical `yc.java:23`
			// （`new zl(11, akc.f).b("swordIron").useVanillaTexture("iron_sword")`）；原写 STONE_SWORD 系误译
			// （R196 无石剑：dump 名称探针「石剑」0 命中、TSV 无石剑）。
			ItemStack sword = new ItemStack(Items.IRON_SWORD);
			com.mite.content.MiteQuality.set(sword, com.mite.content.MiteQuality.POOR); // R196 setQuality(poor)
			sword = MiteMobEquipment.randomizeForMob(self, sword, false);
			self.setItemSlot(EquipmentSlot.MAINHAND, sword);
			ci.cancel();
			return;
		}

		Item weapon = null;

		if (type == 2 && random.nextInt(20) == 0) {
			// R196 tr.addRandomWeapon:187 reads MinecraftServer.getOverworld(), even in another dimension.
			int day = com.mite.content.MiteWorldAchievements.dayOfWorld(self.level().getServer().overworld());

			if (day >= 10) {
				weapon = mite$skeletonItem(day >= 20 && !random.nextBoolean() ? "mite:rusted_iron_sword"
						: "mite:rusted_iron_dagger");
				ItemStack stack = weapon == null ? ItemStack.EMPTY : new ItemStack(weapon);
				stack = MiteMobEquipment.randomizeForMob(self, stack, false);

				if (!stack.isEmpty()) {
					self.setItemSlot(EquipmentSlot.MAINHAND, stack);
					// tr.addRandomEquipment:197-200 also calls bw after the rare weapon branch.
					com.mite.content.MiteMobArmor.addRandomArmor(self);
					ci.cancel();
					return;
				}
			}
		}

		weapon = mite$skeletonItem(type == 2 ? "mite:wood_club" : "minecraft:bow");

		if (weapon != null) {
			ItemStack stack = new ItemStack(weapon);
			stack = MiteMobEquipment.randomizeForMob(self, stack, true);
			self.setItemSlot(EquipmentSlot.MAINHAND, stack);
		}

		// R196 tr.addRandomEquipment:197-200 = addRandomWeapon() + bw()（随机护甲）
		com.mite.content.MiteMobArmor.addRandomArmor(self);

		ci.cancel();
	}

	/**
	 * 2026-10-14：本方法原名 {@code mite$item}，与 {@link R196LongdeadEquipmentMixin} 的**同名 helper** 冲突
	 * （二者都 {@code @Mixin(AbstractSkeleton.class)}）⇒ Mixin 报 `Method overwrite conflict ... Skipping` 并**跳过其中一个**。
	 * 两处实现**逐字等价**（行为无损），但为消除隐患**改名**为唯一名 + {@code @Unique}。
	 */
	@Unique
	private static Item mite$skeletonItem(String id) {
		return BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElse(null);
	}
}
