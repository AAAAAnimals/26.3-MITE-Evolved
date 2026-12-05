package com.mite.mixin;

import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

/**
 * R196 僵尸猪人（{@code tn extends tw}，`nt:183` `"PigZombie"`）属性：
 * {@code tn.az():16-20} = 基类 {@code tw}（followRange 40、speed 0.23、damage 5，见 {@code R196ZombieAttributesMixin}）
 * + {@code bp}(spawnReinforcements) 0.0、**movementSpeed 0.5、attackDamage 8**。
 *
 * <p>现代 {@code ZombifiedPiglin.createAttributes()} 为 speed 0.23 / damage 5（原版值）。
 * R196 的岩浆怪（{@code tl}）speed 0.2 与现代 {@code MagmaCube} 一致 → 无需改动（登记）。
 */
@Mixin(ZombifiedPiglin.class)
public abstract class R196ZombifiedPiglinAttributesMixin extends net.minecraft.world.entity.monster.zombie.Zombie {
	protected R196ZombifiedPiglinAttributesMixin(net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.monster.zombie.Zombie> type,
			net.minecraft.world.level.Level level) { super(type, level); }

	@org.spongepowered.asm.mixin.Unique
	private static final net.minecraft.resources.Identifier mite$attackingSpeedId = net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", "r196_pigman_attacking");
	@org.spongepowered.asm.mixin.Unique
	private static final net.minecraft.world.entity.ai.attributes.AttributeModifier mite$attackingSpeed =
			new net.minecraft.world.entity.ai.attributes.AttributeModifier(mite$attackingSpeedId, 0.45,
					net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE);
	@org.spongepowered.asm.mixin.Unique private net.minecraft.world.entity.LivingEntity mite$previousTarget;

	/** tn:29-38: compare references and update before the inherited tick, including babies. */
	@Override public void tick() {
		net.minecraft.world.entity.LivingEntity target = this.getTarget();
		if (this.mite$previousTarget != target && !this.level().isClientSide()) {
			var speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
			speed.removeModifier(mite$attackingSpeedId);
			if (target != null) speed.addTransientModifier(mite$attackingSpeed);
		}
		this.mite$previousTarget = target;
		((com.mite.content.MiteEntityIdentity.PigmanAngerState) this).mite$tickAngerSound();
		super.tick();
	}

	@org.spongepowered.asm.mixin.injection.Redirect(method = "customServerAiStep", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addTransientModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
	private void mite$suppressModernAngerSpeed(net.minecraft.world.entity.ai.attributes.AttributeInstance instance,
			net.minecraft.world.entity.ai.attributes.AttributeModifier modifier) { }

	@org.spongepowered.asm.mixin.injection.Redirect(method = "customServerAiStep", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;removeModifier(Lnet/minecraft/resources/Identifier;)Z"))
	private boolean mite$suppressModernAngerRemoval(net.minecraft.world.entity.ai.attributes.AttributeInstance instance,
			net.minecraft.resources.Identifier id) { return false; }

	@ModifyReturnValue(method = "createAttributes", at = @At("RETURN"))
	private static AttributeSupplier.Builder mite$r196ZombifiedPiglinAttributes(AttributeSupplier.Builder original) {
		return original
				.add(Attributes.SPAWN_REINFORCEMENTS_CHANCE, 0.0)
				.add(Attributes.MOVEMENT_SPEED, 0.5)
				.add(Attributes.ATTACK_DAMAGE, 8.0);
	}
}
