package com.mite.mixin;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * O-264：酿造台按 R196 {@code arx} 的 **4 槽**语义（3 药水 + 1 原料，**无燃料**）。
 *
 * <p>26.3 是 5 槽（第 4 槽 = 燃料）且 {@code serverTick:166} 要求 {@code fuel > 0} 才会开始酿造，
 * {@code :134} 还会消耗燃料物品。R196 没有燃料槽也没有燃料消耗 ⇒：
 * <ul>
 *   <li>第 4 槽拒绝放入（{@code canPlaceItem} 恒 false；GUI 侧由 F1 的 {@code R196DisabledSlot} 呈现）；</li>
 *   <li>把 {@code serverTick} 里对该字段的**读取**统一改为 {@code max(x,1)}：既不消耗燃料，也始终满足酿造门；
 *       时序（400 tick / speedMultiplier）与药水位更新完全沿用现代实现，未改。</li>
 * </ul>
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(BrewingStandBlockEntity.class)
public class R196BrewingStandFourSlotsMixin {
	/** 26.3 {@code BrewingStandBlockEntity.FUEL_SLOT}。 */
	private static final int R196_FUEL_SLOT = 4;

	@Inject(method = "canPlaceItem", at = @At("HEAD"), cancellable = true)
	private void mite$r196NoFuelSlot(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		if (slot == R196_FUEL_SLOT) {
			cir.setReturnValue(false);
		}
	}

		@Redirect(
			method = "serverTick",
			at = @At(
					value = "FIELD",
					target = "Lnet/minecraft/world/level/block/entity/BrewingStandBlockEntity;fuel:I",
					opcode = Opcodes.GETFIELD
			)
	)
	private static int mite$r196FuellessBrewing(BrewingStandBlockEntity owner, net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state, BrewingStandBlockEntity entity) {
		// R196 arx：酿造不需要燃料（4 槽）。读取处一律视为「有燃料」，写入（fuel--）保留但不影响判定。
		return Math.max(((BrewingStandFuelAccessor) (Object) entity).mite$fuel(), 1);
	}

	/** A-339：doBrew 会丢掉输入 custom_effects，先记下三个瓶。 */
	private static ItemStack[] mite$brewInputs;

	/**
	 * A-338 / A-339：现代配方输出预定义时长（溅射抗火 3600、长效再生 1800）。
	 * R196 {@code zp.b} 溅射 {@code round(duration*0.75+0.5)} → 2701；长效再生公式 → 2400。
	 * 女巫掉落瓶带 holder 才能匹配火药/红石；出口按输入 custom_effects 把时长改回。
	 */
	@Inject(method = "doBrew", at = @At("HEAD"))
	private static void mite$r196CaptureBrewInputs(ServerLevel level, BlockPos pos, BrewingStandBlockEntity entity,
			CallbackInfo ci) {
		mite$brewInputs = new ItemStack[3];
		for (int dest = 0; dest < 3; dest++) {
			mite$brewInputs[dest] = entity.getItem(dest).copy();
		}
	}

	@Inject(method = "doBrew", at = @At("TAIL"))
	private static void mite$r196RewriteBrewDurations(ServerLevel level, BlockPos pos, BrewingStandBlockEntity entity,
			CallbackInfo ci) {
		ItemStack[] inputs = mite$brewInputs;
		mite$brewInputs = null;
		if (inputs == null) {
			return;
		}
		for (int dest = 0; dest < 3; dest++) {
			ItemStack stack = entity.getItem(dest);
			PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
			if (contents == null || contents.potion().isEmpty()) {
				continue;
			}
			String id = contents.potion().get().unwrapKey().map(key -> key.identifier().toString()).orElse("");
			boolean splash = stack.is(Items.SPLASH_POTION);
			int forced = switch (id) {
				case "minecraft:fire_resistance", "minecraft:long_fire_resistance" -> splash ? 2701 : 3600;
				case "minecraft:long_regeneration" -> 2400;
				default -> -1;
			};
			List<MobEffectInstance> effects = new ArrayList<>();
			boolean changed = false;
			for (MobEffectInstance instance : contents.getAllEffects()) {
				int ticks = instance.getDuration();
				if (!instance.getEffect().value().isInstantaneous()) {
					if (forced >= 0) {
						ticks = forced;
					} else {
						ticks = mite$r196ScaledDuration(inputs[dest], instance, splash);
					}
				}
				changed |= ticks != instance.getDuration();
				effects.add(new MobEffectInstance(instance.getEffect(), ticks, instance.getAmplifier()));
			}
			if (!changed) {
				continue;
			}
			stack.set(DataComponents.POTION_CONTENTS,
					new PotionContents(contents.potion(), contents.customColor(), effects, contents.customName()));
		}
	}

	/** 火药把可饮用瓶变成溅射时，按输入 custom_effects 做 R196 0.75 折减。 */
	private static int mite$r196ScaledDuration(ItemStack input, MobEffectInstance output, boolean splash) {
		PotionContents in = input.get(DataComponents.POTION_CONTENTS);
		if (in == null) {
			return output.getDuration();
		}
		for (MobEffectInstance prior : in.customEffects()) {
			if (!prior.getEffect().equals(output.getEffect())) {
				continue;
			}
			int duration = prior.getDuration();
			if (splash && !input.is(Items.SPLASH_POTION) && !prior.getEffect().value().isInstantaneous()) {
				duration = (int) Math.round(duration * 0.75 + 0.5);
			}
			return duration;
		}
		return output.getDuration();
	}

	/**
	 * A-341：R196 {@code arx} 的材料缓存 {@code f} 不进 NBT，读档后缺省 0，
	 * 首个活跃帧因材料 id 不一致把剩余时间清 0，下一帧才重新开 400 tick。
	 * 现代加载会重建 ingredient，所以这里在读档后清 brewTime，让它重新开酿。
	 */
	@Inject(method = "loadAdditional", at = @At("TAIL"))
	private void mite$r196ResetBrewAfterLoad(net.minecraft.world.level.storage.ValueInput input, CallbackInfo ci) {
		// A-341 exact: arx.f 不入 NBT（读档后为 0），brewTime 保留；首个 tick 先 d--，d==0 照常完成，否则 f!=材料 → 清 0，下一 tick 再开 400（arx.java:22-38）。
		((BrewingStandBrewTimeAccess) (Object) this).mite$setIngredient(null);
	}

	@Inject(method = "serverTick", at = @At("HEAD"))
	private static void mite$r196SkipFuelConsumption(ServerLevel level, BlockPos pos, BlockState state,
			BrewingStandBlockEntity entity, CallbackInfo ci) {
		// 不消耗燃料物品：现代 :132-151 的燃料消耗只在 brewingFuel != null 时发生，而第 4 槽已拒绝放入，
		// 因此这里无需额外处理；保留钩子以便日后若有数据包注入 BREWING_FUEL 组件时仍为 4 槽语义。
	}

	/** CRAFTING-01：材料槽按 R196 {@code yc.x()}（有药水串即可放）。 */
	@Inject(method = "canPlaceItem", at = @At("HEAD"), cancellable = true)
	private void mite$r196IngredientSlot(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		if (slot == 3) {
			cir.setReturnValue(com.mite.content.MitePotionHelper.ingredientRule(mite$id(stack)) != null);
		}
	}

	/** CRAFTING-01：canonical {@code arx.l():52-82}，替换现代配方表。 */
	@Inject(method = "isBrewable", at = @At("HEAD"), cancellable = true)
	private static void mite$r196IsBrewable(ServerLevel level, BrewingStandBlockEntity entity,
			CallbackInfoReturnable<Boolean> cir) {
		ItemStack ingredient = entity.getItem(3);
		String rule = ingredient.isEmpty() ? null : com.mite.content.MitePotionHelper.ingredientRule(mite$id(ingredient));
		if (rule == null) {
			cir.setReturnValue(false);
			return;
		}
		for (int i = 0; i < 3; i++) {
			int old = com.mite.content.MitePotions.getSubtype(entity.getItem(i));
			if (old >= 0 && com.mite.content.MitePotionHelper.brewResult(old, rule) >= 0) {
				cir.setReturnValue(true);
				return;
			}
		}
		cir.setReturnValue(false);
	}

	/** CRAFTING-01：canonical {@code arx.u():84-111}。 */
	@Inject(method = "doBrew", at = @At("HEAD"), cancellable = true)
	private static void mite$r196DoBrew(ServerLevel level, BlockPos pos, BrewingStandBlockEntity entity, CallbackInfo ci) {
		ci.cancel();
		mite$brewInputs = null;
		ItemStack ingredient = entity.getItem(3);
		String rule = com.mite.content.MitePotionHelper.ingredientRule(mite$id(ingredient));
		if (rule == null) return;
		for (int i = 0; i < 3; i++) {
			int old = com.mite.content.MitePotions.getSubtype(entity.getItem(i));
			if (old < 0) continue;
			int next = com.mite.content.MitePotionHelper.brewResult(old, rule);
			if (next >= 0) entity.setItem(i, com.mite.content.MitePotions.createStack(next));
		}
		net.minecraft.world.item.ItemStackTemplate remainder = ingredient.getItem().getCraftingRemainder();
		if (remainder != null) {
			entity.setItem(3, remainder.create());
		} else {
			ingredient.shrink(1);
			entity.setItem(3, ingredient);
		}
		level.levelEvent(1035, pos, 0);
	}

	private static String mite$id(ItemStack stack) {
		return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
	}
}