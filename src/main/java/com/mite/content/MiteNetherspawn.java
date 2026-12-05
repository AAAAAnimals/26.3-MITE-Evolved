package com.mite.content;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.level.Level;
import net.minecraft.core.particles.ParticleTypes;

/**
 * R196 {@code EntityNetherspawn}.  Canonical evidence:
 * {@code EntityNetherspawn.c:26-31,38-40,58-64}; this is intentionally a
 * separate entity rather than a normal Silverfish alias.
 */
public final class MiteNetherspawn extends MiteSilverfish {
	private int ticksUntilNextFizzSound;

	public MiteNetherspawn(EntityType<? extends Silverfish> type, Level level) {
		super(type, level);
		// AI-A21：R196 EntityNetherspawn.java:6 `this.k().a(true)`（rf.java:22-24 avoid_water）。
		// 同 MiteHellhound:72-73 口径经 MiteNavigatorFlags 落地（canFloat=false + WATER malus=-1）。
		MiteNavigatorFlags.of(this).install().setAvoidsWater(true);
	}

	@Override
	public EntityType<? extends Silverfish> getType() {
		return MiteEntities.NETHERSPAWN;
	}

	@Override
	public void tick() {
		// canonical EntityNetherspawn:12/26/60 用 nn.G()：材质水命中（H()=ae），或脚部/脚+高度两处列级降水；
		// 宿主 isInWaterOrRain() 是流体态（waterlogged 也算）且只查站位 ⇒ 改走 MiteWetTicks 的材质口径。
		boolean wet = MiteWetTicks.isWet(this);
		if (level().isClientSide()) {
			if (wet) {
				int count = MiteWetTicks.isInWaterMaterial(this) ? 10 : 1;
				for (int i = 0; i < count; i++) {
					// nn.spawnParticles: Gaussian motion precedes float positions.
					double dx = getRandom().nextGaussian() * 0.02F;
					double dy = getRandom().nextGaussian() * 0.02F;
					double dz = getRandom().nextGaussian() * 0.02F;
					level().addParticle(ParticleTypes.POOF,
							getX() + getRandom().nextFloat() * getBbWidth() * 2.0F - getBbWidth(),
							getY() + getRandom().nextFloat() * getBbHeight(),
							getZ() + getRandom().nextFloat() * getBbWidth() * 2.0F - getBbWidth(),
							dx, dy, dz);
				}
			}
			level().addParticle(ParticleTypes.LARGE_SMOKE,
					getX() + (getRandom().nextDouble() - 0.5D) * getBbWidth(),
					getY() + getRandom().nextDouble() * getBbHeight(),
					getZ() + (getRandom().nextDouble() - 0.5D) * getBbWidth(),
					0.0D, 0.0D, 0.0D);
		} else if (wet && --ticksUntilNextFizzSound <= 0) {
			// canonical nn:302-314 spentTickInLava：world.a(this, "random.fizz", 0.7F, 1.6+(f-f)*0.4)
			playSound(MiteSounds.RANDOM_FIZZ, 0.7F,
					1.6F + (getRandom().nextFloat() - getRandom().nextFloat()) * 0.4F);
			ticksUntilNextFizzSound = getRandom().nextInt(7) + 2;
			if (getRandom().nextInt(MiteWetTicks.isInWaterMaterial(this) ? 1 : 4) == 0) {
				hurtServer((ServerLevel) level(), MiteDamageSources.water(level()), 1.0F);
			}
		}
		super.tick();
	}

	@Override
	public boolean fireImmune() {
		return true;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		boolean wasAlive = isAlive();
		boolean accepted = super.hurtServer(level, source, damage);
		// EntityDamageResult.entityWasDestroyed is a death transition, not hit success.
		if (accepted && wasAlive && !isAlive() && !MiteWetTicks.isWet(this)
				&& !isEyeInFluid(FluidTags.LAVA) && !(source.getDirectEntity() instanceof Snowball)
				&& !MiteDamageSources.isWater(source)) {
			// EntityNetherspawn.java:60-64 顺序：entityFX(EnumEntityFX.frags) → createExplosion → x()。
			// getFragParticle() 在 EntityNetherspawn:43-45 覆写为 yc.fragsNetherspawn 的 id。
			MiteFragParticles.frags(level, this, MiteFragItems.fragsNetherspawn());
			level.explode(this, getX(), getY() + getBbHeight() / 4.0F, getZ(),
					1.0F, true, Level.ExplosionInteraction.BLOCK);
			discard(); // nn.x after the death explosion
		}
		return accepted;
	}




	public static AttributeSupplier.Builder createAttributes() {
		// R196 EntityNetherspawn（extends tq，无自身 az）→ tq.az:10-15 = maxHealth 8 / movementSpeed 0.6 / attackDamage 3；
		// followRange 承 tm:237-240 = 32（此前误设 8）。
		// R196SilverfishLegacyAiMixin applies the canonical legacy Silverfish AI to this subclass as well.
		return Silverfish.createAttributes()
				.add(Attributes.MOVEMENT_SPEED, 0.6)
				.add(Attributes.ATTACK_DAMAGE, 3.0)
				.add(Attributes.FOLLOW_RANGE, 32.0);
	}

	/** EntityNetherspawn.a:48-49: preserve netherrack, quartz ore and gold ore. */
	@Override
	public boolean shouldBlockExplode(net.minecraft.world.level.Explosion explosion,
			net.minecraft.world.level.BlockGetter world, net.minecraft.core.BlockPos pos,
			net.minecraft.world.level.block.state.BlockState state, float power) {
		return !state.is(net.minecraft.world.level.block.Blocks.NETHERRACK)
				&& !state.is(net.minecraft.world.level.block.Blocks.NETHER_QUARTZ_ORE)
				&& !state.is(net.minecraft.world.level.block.Blocks.GOLD_ORE)
				&& !state.is(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
						net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", "nether_gold_ore")))
				&& super.shouldBlockExplode(explosion, world, pos, state, power);
	}
}
