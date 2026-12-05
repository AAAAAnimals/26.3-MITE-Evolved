package com.mite.mixin;

import com.mite.content.MiteGelatinousSpheres;
import com.mite.content.MiteThrownGelatinousSphere;
import com.mite.food.MiteActivityHunger;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 工单 #40 §C：R196 {@code ItemGelatinousSphere.onItemRightClick}（5 子类型凝胶球右键投掷）。
 *
 * <p>端口以 5 个独立物品表达子类型（见 {@link MiteGelatinousSpheres}）；本 mixin 在
 * {@code Item.use} HEAD 处对它们生成 {@link MiteThrownGelatinousSphere}（飞行由
 * {@code R196ThrowableLaunchMixin} 按 R196 散布接管，速度 **1.2F** 经 {@code pow} 传入）。
 *
 * <p><b>登记（适配）**：同 {@code ItemBrickUseMixin}——消耗 {@code shrink(1)}、饥饿
 * {@link MiteActivityHunger#add}(0.25F)、音效 {@code random.bow}↔{@code ARROW_SHOOT}、客户端 {@code bobItem}↔{@code SUCCESS}。
 */
@Mixin(Item.class)
public abstract class ItemGelatinousSphereUseMixin {
	@Inject(method = "use", at = @At("HEAD"), cancellable = true)
	private void mite$r196SphereThrow(Level level, Player player, InteractionHand hand,
			CallbackInfoReturnable<InteractionResult> cir) {
		Item self = (Item) (Object) this;

		if (MiteGelatinousSpheres.subtypeOf(self) < 0) {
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
					0.4F / (com.mite.content.MiteR196ItemRandom.RANDOM.nextFloat() * 0.4F + 0.8F));
			Projectile.spawnProjectileFromRotation(MiteThrownGelatinousSphere::new, (ServerLevel) level,
					new ItemStack(self), player, 0.0F, 1.2F, 1.0F);
		}

		cir.setReturnValue(InteractionResult.SUCCESS);
	}
}
