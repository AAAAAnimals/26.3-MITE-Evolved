package com.mite.content;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * R196 宝石/岩块右键献祭（{@code ItemRock.java:15-52}）：
 *
 * <pre>
 * 15-23 getExperienceValueWhenSacrificed:
 *   dye#4(lapis) → 25; cb(quartz ItemRock 150) → 50; bJ(emerald ItemRock 132) → 250; p(diamond ItemRock 8) → 500; 其它 0
 * 29-47 onItemRightClick:
 *   xp = getExperienceValueWhenSacrificed(held); if (xp &lt; 1) return false;
 *   服务端: causeBreakingItemEffect(item, hotbar) + convertOneOfHeldItem(null)（**无条件** --stack，创造也消耗）+ player.s(xp)
 *   客户端: bobItem(); return true
 * 49-56 addInformation（仅 extended_info/高级提示）：灰色 "item.tooltip.XPEach"
 * </pre>
 *
 * <p>破坏特效（{@code bcw.java:1802-1809}）：{@code renderBrokenItem(entity, item)} + 音效——
 * 物品**是** {@code ItemRock} 或染料（即本类全部献祭物）时用 {@code random.glass}（音量 0.25、音高
 * {@code 0.8F + world.s.nextFloat()*0.4F}），否则 {@code random.break}(0.8)。端口对应
 * {@code ITEM} 粒子 + {@link SoundEvents#GLASS_BREAK}（音量 0.25、世界随机音高）。
 */
public final class MiteRockSacrifice {
	private MiteRockSacrifice() {
	}

	/** {@code ItemRock.getExperienceValueWhenSacrificed:15-23}。 */
	public static int xpValue(ItemStack stack) {
		if (stack.is(Items.LAPIS_LAZULI)) {
			return 25; // yc.aY subtype 4
		}

		if (stack.is(Items.QUARTZ)) {
			return 50; // yc.cb (ItemRock quartz)
		}

		if (stack.is(Items.EMERALD)) {
			return 250; // yc.bJ (ItemRock emerald)
		}

		if (stack.is(Items.DIAMOND)) {
			return 500; // yc.p (ItemRock diamond)
		}

		return 0;
	}

	/** 返回是否发生了献祭（服务端执行效果；客户端仅表示"已消费点击"，由调用方返回 SUCCESS 触发摆臂预测）。 */
	public static boolean sacrifice(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		int xp = xpValue(stack);

		if (xp < 1) {
			return false;
		}

		if (level.isClientSide()) {
			return true; // player.bobItem()
		}

		if (level instanceof ServerLevel serverLevel) {
			// renderBrokenItem + random.glass(0.25, 0.8F + world.s.nextFloat() * 0.4F)
			serverLevel.sendParticles(new ItemParticleOption(ParticleTypes.ITEM,
							net.minecraft.world.item.ItemStackTemplate.fromNonEmptyStack(stack)),
					player.getX(), player.getY() + player.getBbHeight() / 2.0, player.getZ(), 8, 0.1, 0.1, 0.1, 0.1);
			serverLevel.playSound(null, player.getX(), player.getY() + player.getBbHeight() / 2.0, player.getZ(),
					SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.25F,
					0.8F + serverLevel.getRandom().nextFloat() * 0.4F);
		}

		stack.shrink(1); // convertOneOfHeldItem(null)：无条件消耗 1（含创造）
		player.giveExperiencePoints(xp); // player.s(xp_value)
		return true;
	}

	/** 高级提示行（灰色）。 */
	public static void appendTooltip(ItemStack stack, java.util.function.Consumer<Component> builder) {
		int xp = xpValue(stack);

		if (xp > 0) {
			builder.accept(Component.translatable("item.tooltip.XPEach", xp).withStyle(ChatFormatting.GRAY));
		}
	}
}
