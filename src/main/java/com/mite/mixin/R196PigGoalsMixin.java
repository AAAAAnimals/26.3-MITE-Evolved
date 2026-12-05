package com.mite.mixin;

import com.mite.content.MiteCarrotOnAStickItem;
import com.mite.content.MitePigRideGoal;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 猪的 goal 表（canonical {@code ry.java:8-26}）。
 *
 * <p>补两处：
 * <ul>
 *   <li>{@code ry.java:9} priority 2 的骑乘 goal（{@code pl}，速度 0.3F）——见 {@link MitePigRideGoal}；</li>
 *   <li>{@code ry.java:11-21} priority 4 的 <b>11 条</b> 诱料（逐个独立注册，按表顺序）——现代
 *       替换现代两条诱料 goal，逐条按 R196 顺序添加，speed 1.2、{@code canScare=false}。</li>
 * </ul>
 * 诱料身份：九种萝卜钓竿材质 + {@code yc.bM}（carrot，{@code yc.java:140}）+ {@code aqz.ak}
 * （棕色蘑菇方块物品，{@code aqz.java:79}）。
 */
@Mixin(Pig.class)
public abstract class R196PigGoalsMixin extends net.minecraft.world.entity.animal.Animal {
	protected R196PigGoalsMixin(net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.animal.Animal> type,
			net.minecraft.world.level.Level level) {
		super(type, level);
	}
	/** canonical {@code ry.java:11-21} 的 11 条诱料，顺序即注册顺序。 */
	private static final String[] MITE_TEMPT_ITEMS = {
			"mite:flint_carrot_on_a_stick",
			"mite:obsidian_carrot_on_a_stick",
			"mite:copper_carrot_on_a_stick",
			"mite:silver_carrot_on_a_stick",
			"mite:gold_carrot_on_a_stick",
			"mite:iron_carrot_on_a_stick",
			"mite:mithril_carrot_on_a_stick",
			"mite:adamantium_carrot_on_a_stick",
			"mite:ancient_metal_carrot_on_a_stick",
			"minecraft:carrot",
			"minecraft:brown_mushroom"
	};

	@Inject(method = "registerGoals", at = @At("TAIL"))
	private void mite$r196PigGoals(CallbackInfo ci) {
		Mob self = (Mob) (Object) this;
		MobGoalSelectorAccessor accessor = (MobGoalSelectorAccessor) self;
		// ry:11-21 replaces both host temptations; the modern PIG_FOOD tag is broader.
		accessor.mite$goalSelector().removeAllGoals(goal -> goal instanceof TemptGoal);
		accessor.mite$goalSelector().addGoal(2, new MitePigRideGoal(self, 0.3F));

		for (String path : MITE_TEMPT_ITEMS) {
			var item = BuiltInRegistries.ITEM.getValue(Identifier.parse(path));

			if (item == null) {
				continue;
			}

			accessor.mite$goalSelector().addGoal(4, new TemptGoal((PathfinderMob) self, 1.2, stack -> stack.is(item), false));
		}
	}

	/**
	 * canonical {@code ry.java:44-48}：骑手主手物品 {@code instanceof ws}（MITE 萝卜钓竿类）即可控制；
	 * 现代 {@code Pig.getControllingPassenger:97-100} 只认 {@code Items.CARROT_ON_A_STICK} 单个物品。
	 */
	@Inject(method = "getControllingPassenger", at = @At("HEAD"), cancellable = true)
	private void mite$r196PigControlItem(CallbackInfoReturnable<LivingEntity> cir) {
		Pig self = (Pig) (Object) this;

		if (!self.isSaddled()) {
			return;
		}

		if (self.getFirstPassenger() instanceof Player player
				&& player.getMainHandItem().getItem() instanceof MiteCarrotOnAStickItem) {
			cir.setReturnValue(player);
		}
	}

	/**
	 * canonical yx:45-68 only shears sheep; uf:2469-2477 then dispatches ry:89-103.
	 * Host Entity.interact asks this Mob hook before Pig.mobInteract. Pig must not
	 * consume that upstream equipment-shearing branch; keep the existing pig handler.
	 */
	@Override
	protected boolean canShearEquipment(Player player) {
		return false;
	}

	/** ry:89-103: inherited interaction has priority, then saddle/empty passenger only. */
	@Inject(method = "mobInteract", at = @At("HEAD"), cancellable = true)
	private void mite$r196PigInteraction(Player player, net.minecraft.world.InteractionHand hand,
			CallbackInfoReturnable<net.minecraft.world.InteractionResult> cir) {
		net.minecraft.world.InteractionResult inherited = super.mobInteract(player, hand);
		if (inherited.consumesAction()) {
			cir.setReturnValue(inherited);
			return;
		}
		Pig self = (Pig) (Object) this;
		if (self.isSaddled() && self.getFirstPassenger() == null) {
			if (!self.level().isClientSide()) {
				player.startRiding(self);
			}
			cir.setReturnValue(net.minecraft.world.InteractionResult.SUCCESS);
		} else {
			cir.setReturnValue(net.minecraft.world.InteractionResult.PASS);
		}
	}

	/**
	 * canonical 下骑乘猪的朝向只有一个写入者：{@code pl:35-44}（AI goal，{@code MitePigRideGoal} 已按 SAME 实现
	 * {@code delta = ls.g(rider.A - pig.A) * 0.5F}、限幅 ±5°、{@code pig.A = ls.g(pig.A + delta)}）。猪本体在
	 * {@code on.java:215} 之外没有「骑手→猪」的朝向拷贝，{@code on.java:155 this.B = 0.0F} 更是每 tick 把俯仰清零。
	 *
	 * <p>宿主 {@code Pig.tickRidden}（{@code reference/mc-26.3-src/.../pig/Pig.java:214-220}）却在
	 * {@code :217 this.setRot(controller.getYRot(), controller.getXRot() * 0.5F)} 把朝向整角覆盖成骑手朝向，
	 * {@code :218} 再把 {@code yRotO/yBodyRot/yHeadRot} 同步成该值；而 {@code LivingEntity.aiStep:3032} 先跑
	 * {@code :3080 serverAiStep()}（goal 选择器），之后才在 {@code :3124-3125} 走 {@code travelRidden} →
	 * {@code :2627 this.tickRidden(...)}。也就是说 goal 每 tick 算出的 ±5° 转向会被紧接着的整角覆盖抹掉，
	 * 猪最终总是与骑手同向（F-0536/F-0459 的 DIFF 根因）。
	 *
	 * <p>修法选择（不用 {@code @Redirect} 重算一遍 ±5°）：HEAD 记下「本 tick 的 canonical 最终朝向」（此时 goal 已写），
	 * RETURN 把宿主覆盖掉的值还原并重同步三 yaw。理由：若在 {@code tickRidden} 里再算一次 ±5°，同一 tick 会
	 * 走两步（goal 一步 + 覆盖点一步），转身速率为 canonical 的两倍；而 HEAD 抓到的正是 canonical 结果本身，
	 * 还原既不多转也不少转。俯仰同理还原（R196 不给猪传骑手俯仰）。
	 */
	@org.spongepowered.asm.mixin.Unique
	private float mite$r196RiddenYawCanonical;
	@org.spongepowered.asm.mixin.Unique
	private float mite$r196RiddenPitchCanonical;

	@Inject(method = "tickRidden", at = @At("HEAD"))
	private void mite$r196CaptureRiddenRotation(Player controller, net.minecraft.world.phys.Vec3 riddenInput,
			CallbackInfo ci) {
		Pig self = (Pig) (Object) this;
		this.mite$r196RiddenYawCanonical = self.getYRot();
		this.mite$r196RiddenPitchCanonical = self.getXRot();
	}

	@Inject(method = "tickRidden", at = @At("RETURN"))
	private void mite$r196RestoreRiddenRotation(Player controller, net.minecraft.world.phys.Vec3 riddenInput,
			CallbackInfo ci) {
		Pig self = (Pig) (Object) this;
		self.setYRot(this.mite$r196RiddenYawCanonical);
		self.setXRot(this.mite$r196RiddenPitchCanonical);
		self.yRotO = self.yBodyRot = self.yHeadRot = this.mite$r196RiddenYawCanonical;
	}

	/** ry:137-145: direct constructor deliberately bypasses EntityType peaceful-spawn checks. */
	@Inject(method = "thunderHit", at = @At("HEAD"), cancellable = true)
	private void mite$r196PigLightning(net.minecraft.server.level.ServerLevel level,
			net.minecraft.world.entity.LightningBolt bolt, CallbackInfo ci) {
		Pig self = (Pig) (Object) this;
		if (!self.level().isClientSide()) {
			var pigman = new net.minecraft.world.entity.monster.zombie.ZombifiedPiglin(
					net.minecraft.world.entity.EntityTypes.ZOMBIFIED_PIGLIN, level);
			pigman.snapTo(self.getX(), self.getY(), self.getZ(), self.getYRot(), self.getXRot());
			level.addFreshEntity(pigman);
			self.discard();
		}
		ci.cancel();
	}
}
