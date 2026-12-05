package com.mite.mixin;

import com.mite.food.MiteActivityHunger;
import com.mite.content.MiteThrownBrick;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 工单 #40 §C：R196 {@code ItemBrick}（砖 id 80 / 地狱砖 id 149）的右键投掷 + 最大堆叠。
 *
 * <pre>
 * ItemBrick.onItemRightClick(player, partial_tick, ctrl) {
 *    if (player.onServer()) {
 *       if (!player.inCreativeMode()) { player.convertOneOfHeldItem(null); player.addHungerServerSide(0.25F * aaw.getEnduranceModifier(player)); }
 *       world.a(player, "random.bow", 0.5F, 0.4F / (rand * 0.4F + 0.8F));
 *       world.d(new EntityBrick(world, player, this));
 *    } else { player.bobItem(); }
 *    return true;
 * }
 * </pre>
 *
 * <p>端口现代等价：{@code Item.use(Level, Player, InteractionHand)} HEAD 处对
 * {@code Items.BRICK}/{@code Items.NETHER_BRICK} 生成 {@link MiteThrownBrick}（其飞行由
 * {@code R196ThrowableLaunchMixin} 按 R196 散布/速度接管；R196 类特判速度 **1.2F** 由此处 {@code pow} 传入）。
 *
 * <p><b>登记（适配，最小续接点）**：① 消耗与饥饿——R196 `convertOneOfHeldItem(null)` ⇒ 端口 {@code held.shrink(1)}；
 * `addHungerServerSide(0.25F * enduranceModifier)` ⇒ {@link MiteActivityHunger#add(Player, float)}(0.25F)（该法内部再乘
 * enduranceModifier）；② 音效 `random.bow` ⇒ {@code SoundEvents.ARROW_SHOOT}（0.5 / 0.4·rand 同式）；③ 客户端
 * `player.bobItem()` ⇒ 以 {@code InteractionResult.SUCCESS} 表达（触发挥手）；④ `ItemBrick.d(8)` ⇒
 * {@code getDefaultMaxStackSize} 覆写为 8（R196 {@code yc.cw} 默认 16、本处 8）。
 */
@Mixin(Item.class)
public abstract class ItemBrickUseMixin {
	@Inject(method = "use", at = @At("HEAD"), cancellable = true)
	private void mite$r196BrickThrow(Level level, Player player, InteractionHand hand,
			CallbackInfoReturnable<InteractionResult> cir) {
		Item self = (Item) (Object) this;

		if (self != Items.BRICK && self != Items.NETHER_BRICK) {
			return;
		}

		ItemStack held = player.getItemInHand(hand);

		if (held.isEmpty()) {
			return;
		}

		if (!level.isClientSide()) {
			if (!player.hasInfiniteMaterials()) {
				held.shrink(1);
				MiteActivityHunger.add(player, 0.25F);
			}

			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARROW_SHOOT,
					SoundSource.PLAYERS, 0.5F,
					0.4F / (player.getRandom().nextFloat() * 0.4F + 0.8F));
			Projectile.spawnProjectileFromRotation(MiteThrownBrick::new, (ServerLevel) level,
					new ItemStack(self), player, 0.0F, 1.2F, 1.0F);
		}

		cir.setReturnValue(InteractionResult.SUCCESS);
	}

	/** R196 {@code ItemBrick:8 d(8)}：砖/地狱砖最大堆叠 8。 */
	@Inject(method = "getDefaultMaxStackSize", at = @At("HEAD"), cancellable = true)
	private void mite$r196BrickStackSize(CallbackInfoReturnable<Integer> cir) {
		Item self = (Item) (Object) this;

		if (self == Items.BRICK || self == Items.NETHER_BRICK) {
			cir.setReturnValue(8);
		}
	}
}
