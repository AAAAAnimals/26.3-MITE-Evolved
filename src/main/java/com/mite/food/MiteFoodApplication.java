package com.mite.food;

import com.mite.player.MitePlayerData;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * S1-066：MITE 进食数值应用的**共享函数**（canonical {@code ux.addFoodValue}/{@code jv.addNutrients}）。
 * 由 {@code FoodPropertiesMixin.onConsume} 与古金属牛奶桶的完成路径共同调用；**仅服务端**执行。
 */
public final class MiteFoodApplication {
	private MiteFoodApplication() {
	}

	public static void apply(Player player, ItemStack stack) {
		if (!(player.getFoodData() instanceof MiteFoodData foodData) || !(player instanceof MitePlayerData data)) {
			return;
		}

		Identifier itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
		MiteFoodValues.Value value = MiteFoodValues.get(itemId);
		if (value == null) {
			return;
		}

		if (stack.is(net.minecraft.world.item.Items.MILK_BUCKET) || itemId.getPath().equals("bowl_milk")) {
			player.removeAllEffects(); // yi:13-17 / ItemBowl:11-15: clear before adding food value.
		}
		MiteFoodStats stats = foodData.mite$stats();
		int limit = MiteFoodStats.nutritionLimitForPlayer(player);

		int satiation = value.satiation();
		if (!data.mite$canMetabolizeFoodSugars() && value.sugar() > 0) {
			satiation -= (value.sugar() < 1000) ? 1 : value.sugar() / 1000;
		}
		stats.addSatiation(satiation, limit); // yc.getSatiation不做下限钳制
		stats.addNutrition(value.nutrition(), limit);
		data.mite$addInsulinResistance((int) (value.sugar() * 4.8F));

		int nutrient = value.nutrition() * 8000;
		// jv.addNutrients:407-408，种子额外提供2000必需脂肪，先于普通营养加算。
		if (stack.is(net.minecraft.world.item.Items.WHEAT_SEEDS)) data.mite$addEssentialFats(2000);
		if (value.protein()) {
			data.mite$addProtein(nutrient);
		}
		if (value.essentialFats()) {
			data.mite$addEssentialFats(nutrient);
		}
		if (value.phytonutrients()) {
			data.mite$addPhytonutrients(nutrient);
		}

		// xx:48-50 / ItemBowl:15-17 / zh:95-100: values, one player-RNG burp, then onEaten.
		if (!itemId.getPath().equals("bowl_milk") && !itemId.getPath().equals("bowl_water")
				&& !itemId.getPath().endsWith("milk_bucket")) {
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
					net.minecraft.sounds.SoundEvents.PLAYER_BURP, net.minecraft.sounds.SoundSource.PLAYERS,
					0.5F, player.getRandom().nextFloat() * 0.1F + 0.9F);
		}

		float poisonChance = itemId.equals(Identifier.parse("minecraft:chicken")) ? 0.3F
				: itemId.equals(Identifier.parse("minecraft:rotten_flesh")) ? 0.8F
				: itemId.equals(Identifier.parse("minecraft:poisonous_potato")) ? 0.6F
				: itemId.equals(Identifier.parse("minecraft:spider_eye")) ? 1.0F : 0.0F;
		// xx.onEaten:57-58使用世界随机，配置20为秒，实际400tick。
		if (poisonChance > 0.0F && player.level().getRandom().nextFloat() < poisonChance) {
			int seconds = stack.is(net.minecraft.world.item.Items.POISONOUS_POTATO) ? 5
					: stack.is(net.minecraft.world.item.Items.SPIDER_EYE) ? 5 : 20;
			player.addEffect(new MobEffectInstance(MobEffects.POISON, seconds * 20, 0));
		}
		// xy.onEaten：附魔型无概率调用；普通型走xx的1.0F概率分支。
		if (stack.is(net.minecraft.world.item.Items.ENCHANTED_GOLDEN_APPLE)) {
			player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 1200, 1));
			player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 1200, 0));
			player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1200, 0));
		}
		// yc:63 initializes the ordinary xy with xx.a(regeneration,60,0,1.0F).
		// xy:31-32 delegates to xx:57: consume the world float even at probability1.
		if (stack.is(net.minecraft.world.item.Items.GOLDEN_APPLE)
				&& player.level().getRandom().nextFloat() < 1.0F) {
			player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 1200, 0));
		}
		// zh:106-110：红蘑菇方块食用后的固定效果；原码没有随机分支。
		if (stack.is(net.minecraft.world.item.Items.RED_MUSHROOM)) {
			player.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 0));
			player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 1200, 4));
		}
	}
}
