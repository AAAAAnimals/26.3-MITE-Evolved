package com.mite.mixin;

import com.mite.content.MiteGhoul;
import com.mite.content.MiteLooting;
import com.mite.content.MiteMobLoot;
import com.mite.content.MiteRevenant;
import com.mite.content.MiteWight;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 僵尸掉落（{@code EntityZombie}）：
 * <ul>
 *   <li>取消原版掉落，改由本 mixin 统一按 R196 概率表产出；</li>
 *   <li>腐肉 {@code nextFloat() < (killedByPlayer ? 0.5 : 0.25)}；</li>
 *   <li>僵尸猪人：{@code nextInt(2 + looting)} 个金粒；</li>
 *   <li>{@code killedByPlayer && nextInt(200) < 5 + looting * 2} 时掉稀有物：猪人掉金锭，
 *       村民僵尸掉种子/胡萝卜/土豆/洋葱，普通僵尸掉铜粒/银粒/金粒/铁粒。</li>
 * </ul>
 *
 * <p><b>移植注</b>：26.3 的 {@code dropCustomDeathLoot} 声明于 {@code Mob}
 * （{@code javap net.minecraft.world.entity.Mob} 可证；{@code Zombie} 仅声明 {@code createAttributes}），
 * Mixin 的 {@code method=} 不解析父类，故本 mixin 挂 {@code Mob} 并以 {@code instanceof Zombie} 门控；
 * 掉落逻辑与随机调用顺序保持不变。
 *
 * <p><b>登记（未完成）</b>：R196 的 {@code recently_hit_by_player} 以现代 {@code killedByPlayer} 近似。
 */
@Mixin(net.minecraft.world.entity.Mob.class) // 26.3: dropCustomDeathLoot 声明于 Mob
public abstract class R196ZombieDropsMixin {
	/**
	 * canonical {@code og.java:546} / {@code og:553-555}：生物**真正把地面物品穿上身/握上手**时
	 * （{@code this.e[var5] = 2.0F}，且仅 {@code var5 == 0} 时置 {@code picked_up_a_held_item}）才置标记。
	 *
	 * <p>26.3 的唯一入口链是 {@code Mob.pickUpItem(ServerLevel, ItemEntity):517-528} →
	 * {@code equipItemIfPossible(...):530-557} → {@code setItemSlotAndDropWhenKilled(slot, stack):551}；
	 * 后者全仓仅此一处调用（定义为 {@code Mob.java:559}）⇒ 在它 HEAD 打标与 canonical 的置位时机逐槽
	 * 一一对应，{@code wantsToPickUp}/{@code canHoldItem} 等前置判定不会误置位（它们返回 false 时不会
	 * 走到 551）。
	 *
	 * <p>本注入与掉落链路无关，放在本 mixin 仅因它已挂 {@code Mob}，可避免新增 mixin 注册行（
	 * {@code mite.mixins.json} 为主窗独占）。
	 */
	@Inject(method = "setItemSlotAndDropWhenKilled", at = @At("HEAD"))
	private void mite$r196MarkPickedUpItem(net.minecraft.world.entity.EquipmentSlot slot,
			net.minecraft.world.item.ItemStack itemStack, CallbackInfo ci) {
		if ((Object) this instanceof net.minecraft.world.entity.Mob self) {
			com.mite.content.MitePickedUpHeldItem.markPickedUp(self, slot);
		}
	}

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void mite$savePickedUpHeldItem(net.minecraft.world.level.storage.ValueOutput output, CallbackInfo ci) {
		// og:330 saves the hand flag; the existing Mob codec stores the slot chances separately (og:305-311).
		Mob self = (Mob) (Object) this;
		if (com.mite.content.MitePickedUpHeldItem.isPickedUp(self,
				net.minecraft.world.entity.EquipmentSlot.MAINHAND)) {
			output.putBoolean("picked_up_a_held_item", true);
		}
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void mite$loadPickedUpHeldItem(net.minecraft.world.level.storage.ValueInput input, CallbackInfo ci) {
		Mob self = (Mob) (Object) this;
		if (input.getBooleanOr("picked_up_a_held_item", false)) {
			com.mite.content.MitePickedUpHeldItem.markPickedUp(self,
					net.minecraft.world.entity.EquipmentSlot.MAINHAND);
		}
	}

	@Inject(method = "dropCustomDeathLoot", at = @At("HEAD"), cancellable = true)
	private void mite$r196ZombieEquipment(ServerLevel level, DamageSource source, boolean killedByPlayer,
			CallbackInfo ci) {
		if (!((Object) this instanceof Zombie self)) {
			return;
		}
		ci.cancel();
		// The cancelled vanilla path would otherwise call LivingEntity's contained-items hook.
		com.mite.content.MiteArrowRecovery.dropContainedItems(self, level);
		com.mite.content.MiteEquipmentDrops.drop(level, self, source, killedByPlayer);
	}

	@Inject(method = "dropFromLootTable(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;Z)V",
			at = @At("TAIL"))
	private void mite$r196ZombieFewItems(ServerLevel level, DamageSource source, boolean killedByPlayer,
			CallbackInfo ci) {
		if (!((Object) this instanceof Zombie self)
				|| self instanceof MiteGhoul || self instanceof MiteWight
				|| Boolean.TRUE.equals(self.getAttached(com.mite.content.MiteAttachments.MASSIVE_FALL_LOOT_DENIED))) {
			return;
		}

		int looting = MiteLooting.modifier(source);
		boolean piglin = self instanceof ZombifiedPiglin;
		// canonical tw:70-72/164-166：bT()（村民僵尸，位 13）或 isRevenant ⇒ 基数 50，否则 200。
		boolean villagerZombie = self instanceof net.minecraft.world.entity.monster.zombie.ZombieVillager;
		int rareBase = !villagerZombie && !(self instanceof MiteRevenant) ? 200 : 50;

		if (self.getRandom().nextFloat() < (killedByPlayer ? 0.5F : 0.25F)) {
			MiteMobLoot.dropAtHalfHeight(level, self, Items.ROTTEN_FLESH);
		}

		if (piglin) {
			int nuggets = self.getRandom().nextInt(2 + looting);
			for (int i = 0; i < nuggets; ++i) {
				MiteMobLoot.dropAtHalfHeight(level, self, Items.GOLD_NUGGET);
			}
		}

		// canonical tw.java:150-152：`recently_hit_by_player && !this.has_taken_massive_fall_damage
		// && this.ab.nextInt(this.getBaseChanceOfRareDrop()) < 5 + damage_source.getLootingModifier() * 2`
		// —— 短路顺序要求：重摔死亡时**不得**先抽 nextInt，否则后续随机序列与 R196 错位。
		boolean massiveFall = Boolean.TRUE.equals(
				self.getAttached(com.mite.content.MiteAttachments.MASSIVE_FALL_DAMAGE));
		if (killedByPlayer && !massiveFall && self.getRandom().nextInt(rareBase) < 5 + looting * 2) {
			if (piglin) {
				MiteMobLoot.dropAtHalfHeight(level, self, Items.GOLD_INGOT); // yc.r
			} else {
				String[] rare;
				if (villagerZombie) {
					rare = new String[] {"minecraft:wheat_seeds", "minecraft:pumpkin_seeds", "minecraft:melon_seeds",
							"minecraft:carrot", "minecraft:potato", "mite:onion"};
				} else {
					rare = new String[] {"mite:copper_nugget", "mite:silver_nugget", "minecraft:gold_nugget",
							"minecraft:iron_nugget"};
				}
				mite$drop(self, level, rare[self.getRandom().nextInt(rare.length)]);
			}
		}
	}

	@Unique
	private static void mite$drop(Zombie self, ServerLevel level, String id) {
		Item item = BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElse(null);
		if (item != null) {
			MiteMobLoot.dropAtHalfHeight(level, self, new ItemStack(item));
		}
	}
}