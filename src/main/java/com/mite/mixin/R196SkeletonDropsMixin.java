package com.mite.mixin;

import com.mite.content.MiteLongdead;
import com.mite.content.MiteLooting;
import com.mite.content.MiteMobLoot;
import com.mite.content.MiteSkeletonTypeHolder;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 骷髅掉落（{@code tr.dropFewItems:145-183}）。现代 {@code skeleton} 战利品表已置空，全部走本方法。
 *
 * <pre>
 * int looting = getLootingModifier();
 * if (bV() == 1) {                                  // 下界型
 *    int n = rand.nextInt(3 + looting) - 1;
 *    if (n &gt; 0 &amp;&amp; !player) n -= rand.nextInt(n + 1);
 *    drop COAL ×n;
 *    if (player &amp;&amp; !massive_fall &amp;&amp; rand.nextInt(200) &lt; 5 + looting*2) drop WITHER_SKELETON_SKULL;
 * } else if (bV() != 2) {                            // 弓手型（近战型 2 不掉箭）
 *    int n = rand.nextInt(2 + looting);
 *    if (n &gt; 0 &amp;&amp; !player) n -= rand.nextInt(n + 1);
 *    if (isLongdead() &amp;&amp; n &gt; 0) n = rand.nextInt(3) == 0 ? 1 : 0;
 *    drop (isLongdead() ? ANCIENT_METAL_ARROW : RUSTED_IRON_ARROW) ×n;
 * }
 * int n = rand.nextInt(3);                           // 所有类型：骨头
 * if (n &gt; 0 &amp;&amp; !player) n -= rand.nextInt(n + 1);
 * drop BONE ×n;
 * </pre>
 *
 * <p>类型取自 {@link MiteSkeletonTypeHolder}（由装备 mixin 掷定）。注入落点为 {@code Mob.dropCustomDeathLoot}
 * （{@code AbstractSkeleton} 未声明）→ 以 {@code instanceof} 门限定。
 *
 * <p><b>登记（近似）</b>：{@code has_taken_massive_fall_damage} 门未接。
 */
@Mixin(net.minecraft.world.entity.Mob.class) // 26.3: dropCustomDeathLoot 声明于 Mob（原为 AbstractSkeleton）
public abstract class R196SkeletonDropsMixin {
	@Inject(method = "dropCustomDeathLoot", at = @At("HEAD"), cancellable = true)
	private void mite$r196SkeletonEquipment(ServerLevel level, DamageSource source, boolean killedByPlayer, CallbackInfo ci) {
		if (!com.mite.content.MiteEntityIdentity.isR196Tr((net.minecraft.world.entity.Entity) (Object) this)) {
			return;
		}
		AbstractSkeleton self = (AbstractSkeleton) (Object) this;
		ci.cancel();
		com.mite.content.MiteArrowRecovery.dropContainedItems(self, level);
		com.mite.content.MiteEquipmentDrops.drop(level, self, source, killedByPlayer);
	}

	@Inject(method = "dropFromLootTable(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;Z)V",
			at = @At("TAIL"))
	private void mite$r196SkeletonFewItems(ServerLevel level, DamageSource source, boolean killedByPlayer, CallbackInfo ci) {
		if (!com.mite.content.MiteEntityIdentity.isR196Tr((net.minecraft.world.entity.Entity) (Object) this)) {
			return;
		}
		AbstractSkeleton self = (AbstractSkeleton) (Object) this;
		// The shared LivingEntity loot hook already drew the massive-fall gate.
		if (Boolean.TRUE.equals(self.getAttached(com.mite.content.MiteAttachments.MASSIVE_FALL_LOOT_DENIED))) {
			return;
		}
		int looting = MiteLooting.modifier(source);
		int type = self instanceof MiteSkeletonTypeHolder holder ? holder.mite$getSkeletonType() : -1;
		boolean longdead = self instanceof MiteLongdead;

		if (type == 1) {
			int numDrops = self.getRandom().nextInt(3 + looting) - 1;

			if (numDrops > 0 && !killedByPlayer) {
				numDrops -= self.getRandom().nextInt(numDrops + 1);
			}

			for (int i = 0; i < numDrops; i++) {
				MiteMobLoot.dropAtHalfHeight(level, self, Items.COAL);
			}

			if (killedByPlayer
					&& !Boolean.TRUE.equals(self.getAttached(com.mite.content.MiteAttachments.MASSIVE_FALL_DAMAGE))
					&& self.getRandom().nextInt(200) < 5 + looting * 2) {
				self.spawnAtLocation(level, new ItemStack(Items.WITHER_SKELETON_SKULL), 0.0F); // tr:158
			}
		} else if (type != 2) {
			int numDrops = self.getRandom().nextInt(2 + looting);

			if (numDrops > 0 && !killedByPlayer) {
				numDrops -= self.getRandom().nextInt(numDrops + 1);
			}

			if (longdead && numDrops > 0) {
				numDrops = self.getRandom().nextInt(3) == 0 ? 1 : 0;
			}

			for (int i = 0; i < numDrops; i++) {
				mite$dropArrow(self, level, longdead ? "mite:ancient_metal_arrow" : "mite:rusted_iron_arrow");
			}
		}

		int numBones = self.getRandom().nextInt(3);

		if (numBones > 0 && !killedByPlayer) {
			numBones -= self.getRandom().nextInt(numBones + 1);
		}

		for (int i = 0; i < numBones; i++) {
			MiteMobLoot.dropAtHalfHeight(level, self, Items.BONE); // yc.aZ
		}
	}

	@Unique
	private static void mite$dropArrow(AbstractSkeleton self, ServerLevel level, String id) {
		Item item = BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElse(null);

		if (item != null) {
			MiteMobLoot.dropAtHalfHeight(level, self, new ItemStack(item));
		}
	}
}