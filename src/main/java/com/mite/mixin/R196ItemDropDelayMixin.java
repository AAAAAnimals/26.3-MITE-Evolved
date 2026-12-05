package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mite.content.MiteR196Math;

import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 掉落实体的**拾取延迟 / 起始年龄**（canonical {@code nn.dropItemStack:1939-1946}，O-243 第 1 条「拾取延迟」半）。
 *
 * <pre>
 * nn:1939-1946 普通生物 dropItemStack 的 {@code entity_item.b=10}；玩家 {@code uf.a/dropPlayerItemWithNoTrajectory}
 * 在 {@code uf:807-808,845-846} 独立写 {@code b=40}。现代共用 {@code createItemStackToDrop} 后按实体类型分流。 </pre>
 *
 * <p><b>映射</b>：现代 {@code LivingEntity.createItemStackToDrop(ItemStack, boolean, boolean):3439-3446} 是生物与玩家共用的宿主入口；R196 普通 {@code nn.dropItemStack} 为10 tick，而 {@code uf.a/dropPlayerItemWithNoTrajectory} 玩家专用入口为40 tick。因此仅 Player 写40，普通生物仍写10。
 *
 * <p><b>RNG</b>：本注入在 {@code randomly} 分支**之后**（RETURN）执行，只写字段，不消耗随机数 ⇒ 与
 * {@code :3452-3453 createItemStackToDrop} 内两次 {@code nextFloat()} 的顺序无关。
 *
 * <p><b>登记</b>：① {@code dropped_by_player} 标志未落（唯一消费点 {@code ss:109} 的
 * {@code !dropped_by_player || tournament_type != score} 只在 **score 竞技**下有意义，竞标赛模式未移植）⇒
 * 常态行为 = 本文件所写（-18000 起算，24000 tick 后消失），score 竞技的「永不消失」分支登记为缺口；
 * ② canonical {@code aqz:1360-1378} 玩家采掘掉落还有「置玩家中心坐标」与 {@code windfall} 分支，未在本注入处理（见
 * {@link R196BlockDropsDelayMixin} 只接 {@code b=0}）。
 */
@Mixin(LivingEntity.class)
public abstract class R196ItemDropDelayMixin {
	/** A-238: retain the host constructor and every RNG draw; only restore uf:810-826 arithmetic. */
	@Inject(method = "createItemStackToDrop", at = @At("HEAD"))
	private void mite$r196BeginDropMotion(ItemStack stack, boolean randomly, boolean thrownFromHand,
			CallbackInfoReturnable<ItemEntity> cir, @Share("mite$r196DropSamples") LocalRef<float[]> samples) {
		if ((Object) this instanceof Player && !stack.isEmpty()) {
			float[] values = new float[6];
			values[5] = randomly ? 1.0F : 0.0F;
			samples.set(values);
		}
	}

	@WrapOperation(method = "createItemStackToDrop", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/util/RandomSource;nextFloat()F"), require = 6)
	private float mite$r196RememberDropRandom(RandomSource random, Operation<Float> original,
			@Share("mite$r196DropSamples") LocalRef<float[]> samples) {
		float value = original.call(random);
		float[] values = samples.get();
		if (values != null) {
			int index = (int) values[4];
			if (index >= 4) throw new IllegalStateException("Unexpected player-drop RNG call count");
			values[index] = value;
			values[4] = index + 1;
		}
		return value;
	}

	@WrapOperation(method = "createItemStackToDrop", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/item/ItemEntity;setDeltaMovement(DDD)V"), require = 2)
	private void mite$r196DropMotion(ItemEntity entity, double x, double y, double z, Operation<Void> original,
			@Share("mite$r196DropSamples") LocalRef<float[]> samples) {
		float[] values = samples.get();
		if (values != null) {
			boolean randomly = values[5] != 0.0F;
			if ((int) values[4] != (randomly ? 2 : 4)) {
				throw new IllegalStateException("Unexpected player-drop RNG call count before motion");
			}
			Player player = (Player) (Object) this;
			Vec3 motion = mite$r196DropVelocity(player.getXRot(), player.getYRot(), randomly, values);
			original.call(entity, motion.x, motion.y, motion.z);
		} else {
			original.call(entity, x, y, z);
		}
	}

	@Unique
	private static Vec3 mite$r196DropVelocity(float pitch, float yaw, boolean randomly, float[] random) {
		if (randomly) {
			float power = random[0] * 0.5F;
			float direction = random[1] * (float) Math.PI * 2.0F;
			return new Vec3(-MiteR196Math.sin(direction) * power, 0.2F,
					MiteR196Math.cos(direction) * power);
		}
		float pitchRadians = pitch / 180.0F * (float) Math.PI;
		float yawRadians = yaw / 180.0F * (float) Math.PI;
		double x = -MiteR196Math.sin(yawRadians) * MiteR196Math.cos(pitchRadians) * 0.3F;
		double z = MiteR196Math.cos(yawRadians) * MiteR196Math.cos(pitchRadians) * 0.3F;
		double y = -MiteR196Math.sin(pitchRadians) * 0.3F + 0.1F;
		float direction = random[0] * (float) Math.PI * 2.0F;
		float power = 0.02F;
		power *= random[1];
		x = x + Math.cos(direction) * power;
		y = y + (random[2] - random[3]) * 0.1F;
		z = z + Math.sin(direction) * power;
		return new Vec3(x, y, z);
	}

	@Inject(method = "createItemStackToDrop", at = @At("RETURN"))
	private void mite$r196ItemDropDelay(ItemStack stack, boolean randomly, boolean thrownFromHand,
			CallbackInfoReturnable<ItemEntity> cir) {
		ItemEntity entity = cir.getReturnValue();

		if (entity == null) {
			return;
		}

		entity.setPickUpDelay((Object) this instanceof Player ? 40 : 10);		// nn:1942 = 10 for ordinary entity drops; uf:808/846 = 40 for player drops.

		if ((Object) this instanceof Player) {
			((ItemEntityAgeAccessor) entity).mite$setAge(-18000);   // nn:1944 `entity_item.a = -18000;`
		}
	}
}
