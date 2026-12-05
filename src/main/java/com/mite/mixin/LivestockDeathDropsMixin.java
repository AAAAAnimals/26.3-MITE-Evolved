package com.mite.mixin;

import com.mite.content.MiteButchering;
import com.mite.content.MiteLivestock;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.cow.AbstractCow;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.equine.Donkey;
import net.minecraft.world.entity.animal.equine.Mule;
import net.minecraft.world.entity.animal.equine.SkeletonHorse;
import net.minecraft.world.entity.animal.equine.ZombieHorse;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** R196 rr/ry/rz/rq.dropFewItems. Replaces, rather than supplements, modern loot. */
@Mixin(LivingEntity.class)
public class LivestockDeathDropsMixin {
	@Inject(method = "dropFromLootTable", at = @At("HEAD"), cancellable = true)
	private void mite$drops(ServerLevel level, DamageSource source, boolean playerKilled, CallbackInfo ci) {
		// R196 rs.dropFewItems:490-508：马/驴/骡/骷髅马/僵尸马（bT(): 0=马 1=驴 2=骡 3=僵尸马 4=骷髅马）。
		// s():483-488 每次调用先 nextInt(4)==0；皮/骨/腐肉；bT()<=2 时 1+nextInt(1+屠宰加成) 生/熟牛肉，bT()==0 再 +nextInt(2)。
		if ((Object) this instanceof AbstractHorse horse) {
			ci.cancel();
			if (horse.isBaby()) return; // of.a(nb):886
			var random = horse.getRandom();
			int variant = mite$horseVariant(horse);
			int numDrops = random.nextInt(3) + 1;
			for (int i = 0; i < numDrops; i++) {
				boolean var1 = random.nextInt(4) == 0;
				if (variant == 4) {
					horse.spawnAtLocation(level, Items.BONE);
				} else if (variant == 3) {
					if (!var1) horse.spawnAtLocation(level, Items.ROTTEN_FLESH);
				} else {
					horse.spawnAtLocation(level, Items.LEATHER);
				}
			}
			if (variant <= 2) {
				int count = 1 + random.nextInt(1 + MiteButchering.modifier(source));
				if (variant == 0) count += random.nextInt(2);
				for (int i = 0; i < count; i++) {
					horse.spawnAtLocation(level, horse.isOnFire() ? Items.COOKED_BEEF : Items.BEEF);
				}
			}
			return;
		}
		if (!MiteLivestock.isR196Livestock(this)) return;
		ci.cancel();
		Animal animal = (Animal)(Object)this;
		if (animal.isBaby()) return; // of.a(nb):886
		MiteLivestock data = (MiteLivestock)this;
		var random = animal.getRandom();
		boolean burning = animal.isOnFire();
		if (animal instanceof AbstractCow) {
			int count = random.nextInt(3) + 1;
			for (int i = 0; i < count; i++) animal.spawnAtLocation(level, Items.LEATHER);
			if (data.mite$isWell()) {
				count = random.nextInt(3) + 1 + random.nextInt(1 + MiteButchering.modifier(source));
				if (count == 1 && random.nextInt(2) == 0) count++;
				for (int i = 0; i < count; i++) animal.spawnAtLocation(level, burning ? Items.COOKED_BEEF : Items.BEEF);
			}
		} else if (animal instanceof Chicken) {
			// rq:125-141: burning chickens drop cooked meat only; feathers belong to the nonburning branch.
			if (!burning) for (int i = 0; i < data.mite$getFeathers(); i++) animal.spawnAtLocation(level, Items.FEATHER);
			if (data.mite$isWell()) animal.spawnAtLocation(level, burning ? Items.COOKED_CHICKEN : Items.CHICKEN);
		} else if (animal instanceof Pig pig) {
			// R196 ry.dropFewItems:110-123：鞍只在有鞍时掉一次 —— 由 R196PigDropsMixin 在
			// dropCustomDeathLoot HEAD 统一处理（并清零原版装备掉率）；这里不再重复掉鞍。
			if (data.mite$isWell()) {
				int count = random.nextInt(3) + 1 + random.nextInt(1 + MiteButchering.modifier(source));
				for (int i = 0; i < count; i++) animal.spawnAtLocation(level, burning ? Items.COOKED_PORKCHOP : Items.PORKCHOP);
			}
		} else if (animal instanceof Sheep sheep) {
			if (!sheep.isSheared() && !burning && random.nextInt(2) == 0) {
				animal.spawnAtLocation(level, BuiltInRegistries.ITEM.getOptional(
						Identifier.withDefaultNamespace(sheep.getColor().getName() + "_wool")).orElseThrow());
			}
			if (data.mite$isWell()) {
				int count = random.nextInt(2) + random.nextInt(1 + MiteButchering.modifier(source));
				if (count < 1) count = 1;
				for (int i = 0; i < count; i++) animal.spawnAtLocation(level, burning ? Items.COOKED_MUTTON : Items.MUTTON);
			}
			if (random.nextInt(2) == 0) animal.spawnAtLocation(level, Items.LEATHER);
		}
	}

	/** R196 {@code rs.bT()}：0=马 1=驴 2=骡 3=僵尸马 4=骷髅马。 */
	private static int mite$horseVariant(AbstractHorse horse) {
		if (horse instanceof SkeletonHorse) return 4;
		if (horse instanceof ZombieHorse) return 3;
		if (horse instanceof Mule) return 2;
		if (horse instanceof Donkey) return 1;
		return 0;
	}
}
