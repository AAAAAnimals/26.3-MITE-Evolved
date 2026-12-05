package com.mite.content;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;

/**
 * canonical {@code ItemVessel.tryEntityInteraction:96-148} 的**水容器灭火/水伤**支（09 / C4 桶族域）。
 *
 * <p>canonical 逐支（{@code reference/MITE-R196-verified-src/ItemVessel.java}）：
 * <ol>
 *   <li>{@code :97-124} {@code EntityLivestock}：挤奶（端口 {@link com.mite.mixin.CowMilkInteractionMixin} 已接）
 *       / 口渴补水（{@code addWater(0.25F * standard_volume)}）；</li>
 *   <li>{@code :125-136} {@code canContentsDouseFire()}（{@code ItemVessel:61-63} = 内容物材质 {@code canDouseFire}
 *       ⇒ **水**）且目标 {@code EntityFireElemental} ⇒ 服务端
 *       {@code attackEntityFrom(new Damage(nb.water, this instanceof wr ? 20.0F : 5.0F))} + {@code causeQuenchEffect()}
 *       + 非创造时换空容器；</li>
 *   <li>{@code :138-148} 同前但目标 {@code EntityNetherspawn} ⇒ {@code wr ? 8.0F : 2.0F}。</li>
 * </ol>
 *
 * <p>端口映射：{@code wr}（金属桶族，构造 {@code standard_volume = 4}）↔ {@link MiteAncientMetalBucket}
 * 家族 + vanilla 铁桶（{@code MiteAncientMetalBucket.metalOf != null}）；其余水容器（{@code ItemBowl} 族 =
 * {@code mite:bowl_water}）↔ 非 {@code wr} ⇒ 5 / 2。伤害类走 R196 独立 {@code nb.water} 的端口
 * {@link MiteDamageSources#water}（**不是**现代溺水）；{@code causeQuenchEffect()} ↔ {@link MiteEntityFX#steamWithHiss}。
 */
public final class MiteVesselInteraction {
	private MiteVesselInteraction() {
	}

	/**
	 * canonical {@code ItemVessel.tryEntityInteraction:125-148}（水容器灭火/水伤支）。
	 *
	 * @return {@code null} = 不适用（交回现代 {@code Item.interactLivingEntity}）；否则为交互结果
	 */
	public static InteractionResult tryEntityInteraction(ItemStack held, Player player, LivingEntity target,
			InteractionHand hand) {
		if (!isWaterVessel(held)) {
			return null;
		}

		// canonical :97-124：家畜支（`else if (this.contains(akc.h))` + `livestock.isThirsty()` ⇒ 补水）。
		if (MiteLivestock.isR196Livestock(target)) {
			MiteLivestock livestock = (MiteLivestock) target;

			if (!livestock.mite$isThirsty()) {
				return null;
			}

			if (!(player.level() instanceof ServerLevel level)) {
				return InteractionResult.SUCCESS;          // canonical `if (player.onServer())` 门
			}

			livestock.mite$addWater(0.25F * standardVolume(held));   // canonical `0.25F * this.standard_volume`
			emptyVessel(player, hand, held);
			return InteractionResult.SUCCESS;
		}

		float damage;

		if (target instanceof MiteFireElemental) {
			damage = isMetalBucket(held) ? 20.0F : 5.0F;   // canonical `this instanceof wr ? 20.0F : 5.0F`
		} else if (target instanceof MiteNetherspawn) {
			damage = isMetalBucket(held) ? 8.0F : 2.0F;    // canonical `this instanceof wr ? 8.0F : 2.0F`
		} else {
			return null;
		}

		if (!(player.level() instanceof ServerLevel level)) {
			return InteractionResult.SUCCESS;              // canonical `if (player.onServer())` 门（客户端只回 true）
		}

		target.hurtServer(level, MiteDamageSources.water(level), damage);   // canonical nb.water
		MiteEntityFX.steamWithHiss(level, target);                          // canonical causeQuenchEffect()
		emptyVessel(player, hand, held);
		return InteractionResult.SUCCESS;
	}

	/** canonical {@code convertOneOfHeldItem(getEmptyVessel())}（非创造模式才换）。 */
	private static void emptyVessel(Player player, InteractionHand hand, ItemStack held) {
		if (!player.getAbilities().instabuild) {
			player.setItemInHand(hand, ItemUtils.createFilledResult(held, player,
					new ItemStack(emptyPeer(held))));
		}
	}

	/**
	 * canonical {@code ItemVessel.standard_volume}：金属桶/奶桶族（{@code wr}/{@code yi}）= 4、{@code ItemBowl} = 1
	 * （与 {@link MiteCauldronInteraction} 同表；此处**不**取 {@code min(volume,3)} —— 那是炼药锅侧的口径）。
	 */
	private static float standardVolume(ItemStack held) {
		return isMetalBucket(held) ? 4.0F : 1.0F;
	}

	/** canonical {@code ItemVessel.canContentsDouseFire():61-63}（水内容物）。 */
	private static boolean isWaterVessel(ItemStack held) {
		if (held.is(bowlWaterItem())) {
			return true;
		}

		return MiteAncientMetalBucket.contentOf(held.getItem()) == MiteAncientMetalBucket.Content.WATER;
	}

	/** canonical {@code this instanceof wr}（金属桶族）。 */
	private static boolean isMetalBucket(ItemStack held) {
		return MiteAncientMetalBucket.metalOf(held.getItem()) != null;
	}

	/** canonical {@code getEmptyVessel()}：同材质空容器。 */
	private static Item emptyPeer(ItemStack held) {
		if (held.is(bowlWaterItem())) {
			return bowlItem();
		}

		Item peer = MiteMetalBuckets.itemFor(MiteAncientMetalBucket.metalOf(held.getItem()),
				MiteAncientMetalBucket.Content.EMPTY);
		return peer == null ? Items.BUCKET : peer;
	}

	private static Item bowlItem() {
		return net.minecraft.core.registries.BuiltInRegistries.ITEM
				.getOptional(net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", "bowl"))
				.orElse(Items.BOWL);
	}

	private static Item bowlWaterItem() {
		return net.minecraft.core.registries.BuiltInRegistries.ITEM
				.getOptional(net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", "bowl_water"))
				.orElse(Items.BOWL);
	}
}
