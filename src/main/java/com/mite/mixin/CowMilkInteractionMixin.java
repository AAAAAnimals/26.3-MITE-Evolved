package com.mite.mixin;

import com.mite.content.MiteAncientMetalBucket;
import com.mite.content.MiteBucketMetal;
import com.mite.content.MiteLivestock;
import com.mite.content.MiteMetalBuckets;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.cow.AbstractCow;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * canonical {@code ItemVessel.tryEntityInteraction:96-109}（挤奶分支）：
 * 手持**空容器**（{@code this.isEmpty()}）对 {@code EntityLivestock}(牛 {@code rr}) 交互时，若
 * {@code cow.getMilk() >= this.standard_volume * 25} 则服务端扣奶并
 * {@code player.convertOneOfHeldItem(new ye(this.getPeerForContents(akc.milk)))}（非创造）。
 *
 * <p>覆盖**全部 7 材质**空桶（canonical {@code wr}/{@code yi} 族）：vanilla 铁（{@code Items.BUCKET}，{@code yc:66}）
 * + 铜/银/金/秘银/艾德曼/古金属（{@link MiteAncientMetalBucket}，{@code Content.EMPTY}）；
 * 碗（{@code yc.G} 空 {@code ItemBowl}，{@code ItemBowl.java:3} {@code standard_volume}=1）→ 端口 {@code mite:bowl}。
 * 产物 = 同材质 {@code getPeerForContents(akc.milk)}（桶 4→牛奶桶、碗 1→{@code bowl_milk}）。
 */
@Mixin(AbstractCow.class)
public class CowMilkInteractionMixin {
	@Inject(method = "mobInteract", at = @At("HEAD"), cancellable = true)
	private void mite$milk(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
		ItemStack held = player.getItemInHand(hand);
		AbstractCow cow = (AbstractCow)(Object)this;
		MiteLivestock data = (MiteLivestock)this;
		if (cow.isBaby()) { cir.setReturnValue(InteractionResult.PASS); return; }

		// canonical yc.G（空碗 ItemBowl，standard_volume=1）：端口注册为 mite:bowl（MiteFoods.registerEmptyBowl）。
		Item miteBowl = BuiltInRegistries.ITEM
				.getOptional(Identifier.fromNamespaceAndPath("mite", "bowl"))
				.orElse(Items.BOWL);
		boolean bowl = held.is(miteBowl) || held.is(Items.BOWL);

		// canonical ItemVessel:96-109：仅**空**容器（contents==null）可挤奶 → 端口 Content.EMPTY / 空碗。
		// 空金属桶覆盖 vanilla 铁 + 铜/银/金/秘银/艾德曼/古金属（MiteMetalBuckets.itemFor(metal, content)）。
		MiteBucketMetal metal = null;
		if (!bowl) {
			if (held.getItem() instanceof MiteAncientMetalBucket vessel
					&& vessel.content() == MiteAncientMetalBucket.Content.EMPTY) {
				metal = vessel.metal();
			} else if (held.is(Items.BUCKET)) {
				metal = MiteBucketMetal.IRON;
			}
			if (metal == null) return;
		}

		// canonical standard_volume：桶 4 → 4*25=100；碗 1 → 1*25=25。
		int volume = bowl ? 1 : 4;
		int cost = volume * 25;
		Item milkItem;
		if (bowl) {
			milkItem = BuiltInRegistries.ITEM
					.getOptional(Identifier.fromNamespaceAndPath("mite", "bowl_milk"))
					.orElse(Items.BOWL);
		} else {
			// canonical getPeerForContents(akc.milk)：同材质牛奶容器（铁→vanilla milk_bucket）。
			milkItem = MiteMetalBuckets.itemFor(metal, MiteAncientMetalBucket.Content.MILK);
			if (milkItem == null) return;
		}
		ItemStack product = new ItemStack(milkItem);

		if (data.mite$getMilk() < cost) { cir.setReturnValue(InteractionResult.PASS); return; }
		if (!cow.level().isClientSide()) {
			data.mite$setMilk(data.mite$getMilk() - cost);
			if (!player.getAbilities().instabuild) {
				MiteAncientMetalBucket.convertOneHeldVessel(player, hand, held, product);
				if (player instanceof ServerPlayer serverPlayer) {
					serverPlayer.containerMenu.broadcastChanges();
				}
			}
		}
		cir.setReturnValue(InteractionResult.SUCCESS);
	}
}
