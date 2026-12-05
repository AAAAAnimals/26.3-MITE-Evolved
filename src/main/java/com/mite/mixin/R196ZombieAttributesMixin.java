package com.mite.mixin;

import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

/**
 * R196 僵尸基类 {@code tw.az():36-42}（{@code tw extends EntityAnimalWatcher}）：
 * followRange 40、movementSpeed 0.23、attackDamage 5；maxHealth 未设 → 默认 20。
 * R196 无护甲属性 → {@code ARMOR 0}（现代 {@code Zombie} 为 2）。
 *
 * <p>{@code zombie.spawnReinforcements = rand*0.1}（{@code tw:41}）是**构造期**抽取，
 * 见本类的构造器注入（现代同式在 {@code Zombie.handleAttributes}，被 finalizeSpawn 取消连坐跳过）。
 * <p>端口 MITE 僵尸系（`MiteGhoul`/`MiteWight`/`MiteRevenant`）在此基值之上覆写自身 R196 值。
 */
@Mixin(Zombie.class)
public class R196ZombieAttributesMixin {
	@ModifyReturnValue(method = "createAttributes", at = @At("RETURN"))
	private static AttributeSupplier.Builder mite$r196ZombieAttributes(AttributeSupplier.Builder original) {
		return original
				.add(Attributes.FOLLOW_RANGE, 40.0)
				.add(Attributes.MOVEMENT_SPEED, 0.23F)
				.add(Attributes.ATTACK_DAMAGE, 5.0)
				.add(Attributes.ARMOR, 0.0);
	}

	/**
	 * R196 {@code tw.az():36-42} draws the attribute base once at construction.
	 * Although {@code tw.attackEntityFrom:92-104} never uses it for spawning, keep the attribute
	 * and its random draw, as well as the separate leader bonus in {@code tw:300-302}.
	 * The vanilla finalizeSpawn roll is replaced by the constructor roll on the R196 spawn path.
	 */
	@Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;)V",
			at = @At("TAIL"))
	private void mite$r196SpawnReinforcementsChance(net.minecraft.world.entity.EntityType<?> type,
			net.minecraft.world.level.Level level, CallbackInfo ci) {
		Zombie self = (Zombie) (Object) this;
		net.minecraft.world.entity.ai.attributes.AttributeInstance reinforcements =
				self.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE);

		if (reinforcements != null) {
			reinforcements.setBaseValue(self.getRandom().nextDouble() * 0.1D);
		}
	}
}
