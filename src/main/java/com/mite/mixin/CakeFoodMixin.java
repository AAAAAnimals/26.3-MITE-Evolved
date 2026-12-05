package com.mite.mixin;

import com.mite.food.MiteFoodData;
import com.mite.food.MiteFoodStats;
import com.mite.food.MiteFoodValues;
import com.mite.food.MiteIngestion;
import com.mite.player.MitePlayerData;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** anh.tryEatCakeSlice：六片，每片2/2/1000整除6糖、蛋白质、无必需脂肪。 */
@Mixin(CakeBlock.class)
public class CakeFoodMixin {
	@Inject(method = "eat", at = @At("HEAD"), cancellable = true)
	private static void mite$eat(LevelAccessor level, BlockPos pos, BlockState state, Player player,
			CallbackInfoReturnable<InteractionResult> cir) {
		if (!(player.getFoodData() instanceof MiteFoodData food) || !(player instanceof MitePlayerData data)) return;
		var value = new MiteFoodValues.Value(2, 2, 1000 / 6, true, false, false, false);
		if (!MiteIngestion.canEatAndDrink(player) || !MiteIngestion.canIngestValue(player, data, food.mite$stats(), value)) {
			cir.setReturnValue(InteractionResult.PASS);
			return;
		}
		if (!player.level().isClientSide()) {
			int limit = MiteFoodStats.nutritionLimitForPlayer(player);
			food.mite$stats().addSatiation(data.mite$canMetabolizeFoodSugars() ? 2 : 1, limit);
			food.mite$stats().addNutrition(2, limit);
			data.mite$addInsulinResistance((int)((1000 / 6) * 4.8F));
			data.mite$addProtein(2 * 8000);
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
					net.minecraft.sounds.SoundEvents.PLAYER_BURP, net.minecraft.sounds.SoundSource.PLAYERS,
					0.5F, player.getRandom().nextFloat() * 0.1F + 0.9F); // anh:81-83
			int eaten = state.getValue(CakeBlock.BITES) + 1;
			if (eaten >= 6) level.removeBlock(pos, false);
			else level.setBlock(pos, state.setValue(CakeBlock.BITES, eaten), 2);
		}
		cir.setReturnValue(InteractionResult.SUCCESS);
	}
}
