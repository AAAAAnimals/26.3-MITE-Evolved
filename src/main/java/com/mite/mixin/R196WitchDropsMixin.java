package com.mite.mixin;

import com.mite.content.MiteLooting;
import com.mite.content.MiteMobLoot;
import com.mite.content.MitePotions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 女巫掉落（{@code EntityWitch}）：取消原版掉落，按 R196 的 18 项权重表产出
 * （{@code nextInt(5 + looting) + 1} 次，每次 {@code nextInt(18)} 选表项）。
 *
 * <p>{@code Mob.dropFromLootTable} runs the few-items phase after the shared fall gate.
 * The custom-death hook then replaces vanilla equipment handling (R196 of:886-893).
 *
 * <p><b>登记（未完成）</b>：R196 的 {@code recently_hit_by_player} 以现代 {@code killedByPlayer} 近似；
 * 药水子类型沿用原版 {@code getRandom().nextInt(6)} 映射到 R196 药水元数据值。
 */
@Mixin(net.minecraft.world.entity.Mob.class) // 26.3: dropCustomDeathLoot 声明于 Mob
public abstract class R196WitchDropsMixin {
	@Inject(method = "dropCustomDeathLoot", at = @At("HEAD"), cancellable = true)
	private void mite$r196WitchEquipment(ServerLevel level, DamageSource source, boolean killedByPlayer, CallbackInfo ci) {
		if (!((Object) this instanceof Witch self)) {
			return;
		}
		ci.cancel();
		com.mite.content.MiteArrowRecovery.dropContainedItems(self, level);
		com.mite.content.MiteEquipmentDrops.drop(level, self, source, killedByPlayer);
	}

	@Inject(method = "dropFromLootTable(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;Z)V",
			at = @At("TAIL"))
	private void mite$r196WitchFewItems(ServerLevel level, DamageSource source, boolean killedByPlayer, CallbackInfo ci) {
		if (!((Object) this instanceof Witch self)
				|| Boolean.TRUE.equals(self.getAttached(com.mite.content.MiteAttachments.MASSIVE_FALL_LOOT_DENIED))) {
			return;
		}
		int numDrops = self.getRandom().nextInt(5 + MiteLooting.modifier(source)) + 1;
		for (int i = 0; i < numDrops; ++i) {
			int index = self.getRandom().nextInt(18);

			switch (index) {
				case 0 -> MiteMobLoot.dropAtHalfHeight(level, self, Items.GLOWSTONE_DUST);
				case 1 -> MiteMobLoot.dropAtHalfHeight(level, self, Items.SUGAR);
				case 2 -> MiteMobLoot.dropAtHalfHeight(level, self, Items.REDSTONE);
				case 3 -> MiteMobLoot.dropAtHalfHeight(level, self, Items.SPIDER_EYE);
				case 4 -> MiteMobLoot.dropAtHalfHeight(level, self, Items.GLASS_BOTTLE);
				case 5 -> MiteMobLoot.dropAtHalfHeight(level, self, Items.GUNPOWDER);
				case 6, 7 -> MiteMobLoot.dropAtHalfHeight(level, self, Items.STICK);
				case 8 -> mite$dropItem(self, level, "mite:flint_knife");
				case 9 -> MiteMobLoot.dropAtHalfHeight(level, self, Items.IRON_NUGGET);
				case 10 -> MiteMobLoot.dropAtHalfHeight(level, self, Items.WHEAT_SEEDS);
				case 11 -> MiteMobLoot.dropAtHalfHeight(level, self, Items.PUMPKIN_SEEDS);
				case 12 -> MiteMobLoot.dropAtHalfHeight(level, self, Items.CARROT);
				case 13 -> MiteMobLoot.dropAtHalfHeight(level, self, Items.POTATO);
				case 14 -> mite$dropItem(self, level, "mite:onion");
				case 15 -> MiteMobLoot.dropAtHalfHeight(level, self, com.mite.content.MiteBlocks.flower("dandelion")); // aqz.ai（R196 蒲公英 = mite:flower_dandelion）
				case 16 -> MiteMobLoot.dropAtHalfHeight(level, self, com.mite.content.MiteBlocks.flower("allium")); // aqz.aj meta 2 = 绒球葱（忠实载体 mite:flower_allium）
				case 17 -> MiteMobLoot.dropAtHalfHeight(level, self, MitePotions.createStack(mite$potionSubtype(self)));
			}
		}
	}


	@Unique
	private static int mite$potionSubtype(Witch self) {
		return switch (self.getRandom().nextInt(6)) {
			case 0 -> 8227;
			case 1 -> 8261;
			case 2 -> 16388;
			case 3 -> 16424;
			case 4 -> 16426;
			default -> 16460;
		};
	}

	@Unique
	private static void mite$dropItem(Witch self, ServerLevel level, String id) {
		Item item = BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElse(null);
		if (item != null) {
			MiteMobLoot.dropAtHalfHeight(level, self, new ItemStack(item));
		}
	}
}
