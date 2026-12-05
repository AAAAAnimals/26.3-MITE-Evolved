package com.mite.mixin;

import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.equine.Donkey;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.equine.Mule;
import net.minecraft.world.entity.animal.equine.SkeletonHorse;
import net.minecraft.world.entity.animal.equine.ZombieHorse;
import net.minecraft.world.level.ServerLevelAccessor;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MOB-AUDIT（2026-10-29，属性核定 P0）：马族出生属性按品种随机化，**不是**固定 53/0.225。
 *
 * <p>canonical 分两段：
 * <ul>
 *   <li>{@code rs.az():574-578}：基线 {@code tp.a=53}、{@code tp.d=0.225}（这段里没有抽签）；</li>
 *   <li>{@code rs.a(oi):1296-1350}（出生时）：按品种覆盖——
 *       马/驴/骡 {@code hp = cP() = 15 + nextInt(8) + nextInt(9)}；
 *       马 {@code speed = cR() = (0.45 + 3×nextDouble()*0.3) * 0.25}，驴/骡 {@code speed = 0.175}；
 *       亡灵马/骷髅马 {@code hp = 15}、{@code speed = 0.2}；
 *       跳跃：驴/骡固定 {@code 0.5}，其余 {@code cQ() = 0.4 + 3×nextDouble()*0.2}；
 *       另 {@code nextInt(5)==0} ⇒ 幼驹（现代 {@code AgeableMobGroupData(0.2F)} 等价）。</li>
 * </ul>
 *
 * <p>旧实现（错误）：在 {@code randomizeAttributes} HEAD 里取消并把 53/0.225 当成最终值 ⇒ 每匹马都 53 血。
 * 现改为：拦掉现代随机化（{@code @Redirect} 空实现，既不写现代值也不消耗 RNG），
 * 再在 {@code finalizeSpawn} 返回前按 canonical 品种分支写入。
 *
 * <p><b>已登记偏差</b>：canonical 的抽签发生在品种 {@code p(var7)/q(var3)} 之后、用实体 RNG（{@code this.ab}）；
 * 现代把品种抽取放在 {@code Horse.finalizeSpawn} 内部，本实现用实体 RNG 在 {@code finalizeSpawn} 末尾补抽
 * ⇒ 数值分布同构、随机流位置不同（实体私有 RNG，不影响世界 RNG 上其它抽取）。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(AbstractHorse.class)
public abstract class R196HorseAttributesMixin {
	/** rs constructor sets 1.4 x 1.6 even when no age transition has occurred. */
	@Inject(method = "<init>", at = @At("RETURN"))
	private void mite$initialCanonicalDimensions(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		((AbstractHorse)(Object)this).refreshDimensions();
	}

	/**
	 * 拦掉 {@code AbstractHorse.finalizeSpawn} 里的现代 {@code randomizeAttributes} 调用。
	 *
	 * <p>该调用点是 {@code AbstractHorse.finalizeSpawn} 里唯一一处，对全部子类（马/驴/骡/亡灵马/骷髅马）生效。
	 */
	@Redirect(method = "finalizeSpawn", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/animal/equine/AbstractHorse;randomizeAttributes(Lnet/minecraft/util/RandomSource;)V"))
	private void mite$r196SkipModernRandomization(AbstractHorse horse, RandomSource random) {
		// canonical az() 的基线由 createBaseHorseAttributes 覆盖；这里不抽任何随机数。
	}

	@Inject(method = "finalizeSpawn", at = @At("RETURN"))
	private void mite$r196HorseSpawnAttributes(ServerLevelAccessor level, DifficultyInstance difficulty,
			EntitySpawnReason reason, SpawnGroupData groupData, CallbackInfoReturnable<SpawnGroupData> cir) {
		AbstractHorse self = (AbstractHorse) (Object) this;
		RandomSource random = self.getRandom();

		// canonical ru.a：0=马 1=驴 2=骡 3=亡灵马 4=骷髅马（现代是不同实体类型）。
		int variant;

		if (self instanceof Donkey) {
			variant = 1;
		} else if (self instanceof Mule) {
			variant = 2;
		} else if (self instanceof ZombieHorse) {
			variant = 3;
		} else if (self instanceof SkeletonHorse) {
			variant = 4;
		} else if (self instanceof Horse) {
			variant = 0;
		} else {
			return; // 非 rs 链（自定义马）/ 其它子类：保持原样
		}

		if (variant != 3 && variant != 4) {
			// rs.java:1326-1328：cP() = 15.0F + nextInt(8) + nextInt(9)
			double health = 15.0F + random.nextInt(8) + random.nextInt(9);
			self.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);

			if (variant == 0) {
				// rs.java:1423-1425：cR() = (0.45 + 3×nextDouble()*0.3) * 0.25
				double speed = (0.45F + random.nextDouble() * 0.3 + random.nextDouble() * 0.3
						+ random.nextDouble() * 0.3) * 0.25;
				self.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(speed);
			} else {
				self.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.175F); // rs.java:1329-1332
			}
		} else {
			self.getAttribute(Attributes.MAX_HEALTH).setBaseValue(15.0F); // rs.java:1334-1336
			self.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.2F);
		}

		if (variant != 1 && variant != 2) {
			// rs.java:1426-1429：cQ() = 0.4 + 3×nextDouble()*0.2
			double jump = 0.4F + random.nextDouble() * 0.2 + random.nextDouble() * 0.2
					+ random.nextDouble() * 0.2;
			self.getAttribute(Attributes.JUMP_STRENGTH).setBaseValue(jump);
		} else {
			self.getAttribute(Attributes.JUMP_STRENGTH).setBaseValue(0.5F); // rs.java:1340-1342
		}

		self.setHealth(self.getMaxHealth()); // rs.java:1344; of.g(aT()) restores current health to the final maximum.
	}
}
