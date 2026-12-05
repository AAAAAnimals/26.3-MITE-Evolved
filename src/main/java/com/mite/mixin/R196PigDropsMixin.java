package com.mite.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 工单 #20 余项：**猪的鞍掉落**（R196 {@code ry.dropFewItems:111-120}）。
 *
 * <pre>
 * protected void dropFewItems(boolean recently_hit_by_player, nb damage_source) {
 *    if (this.bT()) { this.dropItem(yc.aC); }      // ry:112-113：带鞍即掉鞍（yc.aC = 鞍）
 *    ...
 * }
 * </pre>
 *
 * <p><b>移植</b>：26.3 的鞍是**装备槽物品**（{@code EquipmentSlot.SADDLE}，无 {@code isSaddled()}）⇒ 以
 * {@code getItemBySlot(SADDLE).is(Items.SADDLE)} 判定；注入 {@code Mob.dropCustomDeathLoot}（26.3 中该方法
 * 声明于 {@code Mob}，与 {@code R196ZombieDropsMixin} 同点），并与其他 R196 掉落一致地以 {@code instanceof} 门控。
 *
 * <p><b>登记</b>：① R196 的 {@code bT()} 语义以「鞍槽内有鞍」表达；② 需在游戏内确认**不与原版装备掉落重复**
 * （R196 明确掉鞍，故此处按 canonical 补上）。
 */
@Mixin(net.minecraft.world.entity.Mob.class)
public abstract class R196PigDropsMixin {
	@Inject(method = "dropCustomDeathLoot", at = @At("HEAD"))
	private void mite$r196PigSaddle(ServerLevel level, DamageSource source, boolean killedByPlayer, CallbackInfo ci) {
		if (!((Object) this instanceof Pig pig)) {
			return;
		}
		// of:886-889 的重摔门包裹 dropFewItems ⇒ 猪的鞍掉落（ry:110-123）也必须在门内；
		// 该附加数据是 R196MassiveFallDropMixin:38 掷出的 of:887 nextFloat() 结果。
		if (Boolean.TRUE.equals(pig.getAttached(com.mite.content.MiteAttachments.MASSIVE_FALL_LOOT_DENIED))) {
			return;
		}


		if (!pig.getItemBySlot(EquipmentSlot.SADDLE).is(Items.SADDLE)) {
			return;
		}

		// ry:112-114：鞍只掉一次。先清零原版装备掉率，再显式掉出，避免与原版 dropChances 路径重复。
		pig.setDropChance(EquipmentSlot.SADDLE, 0.0F);
		pig.spawnAtLocation(level, new ItemStack(Items.SADDLE)); // ry:113 this.dropItem(yc.aC)
	}
}
