package com.mite.mixin;

import com.mite.content.MiteAncientMetalBucket;
import com.mite.content.MiteBowlItem;
import com.mite.content.MiteMetalBuckets;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 桶类物品的**合成容器物**（canonical {@code wd.java:120-130} 取结果时对每格执行
 * {@code if (var4.b().u()) { ye var5 = new ye(var4.b().t()); ... }}，{@code yc.u()}=有容器物、
 * {@code yc.t()}=容器物为该物品的 {@code container_item}）。
 *
 * <p>canonical 取值（{@code yc.java}）：水/奶/岩浆/石桶的 {@code container_item} 都是**同材质的空桶**
 * ——铁族为原版四件（{@code yc:66-68/76}：{@code Items.BUCKET/WATER_BUCKET/LAVA_BUCKET/MILK_BUCKET}
 * 按 R196 材质 {@code akc.f}=iron 映射），古金属族为 {@code mite:bucket_<metal>}。</p>
 *
 * <p>现代：{@code Item#getCraftingRemainder()}（= {@code Item.craftingRemainingItem} 字段，由
 * {@code Item.Properties.craftRemainder(...)} 在注册时定死，注册完成后不可改）⇒ 本 mixin 在取用时
 * 按 R196 规则给出容器物，覆盖默认 {@code null}。</p>
 *
 * <p><b>登记</b>：canonical {@code :124} 的**放置目标**（同类走库存、异类优先回合成格，见 SF-0036）
 * 由 {@code ResultSlot} 决定，不在本 mixin；本 mixin 只负责「容器物是哪一个」。</p>
 */
@Mixin(Item.class)
public abstract class R196BucketRemainderMixin {
	@Inject(method = "getCraftingRemainder", at = @At("HEAD"), cancellable = true)
	private void mite$r196BucketRemainder(CallbackInfoReturnable<ItemStackTemplate> cir) {
		Item self = (Item) (Object) this;

		if (self instanceof MiteAncientMetalBucket bucket) {
			if (bucket.content() == MiteAncientMetalBucket.Content.EMPTY) {
				return;
			}

			Item empty = MiteMetalBuckets.itemFor(bucket.metal(), MiteAncientMetalBucket.Content.EMPTY);

			if (empty != null) {
				cir.setReturnValue(new ItemStackTemplate(empty));
			}

			return;
		}

		// R196 碗（{@code yi.java:1-15} ItemBowl 有容器物）：水碗/奶碗 → 空碗 mite:bowl。
		if (self instanceof MiteBowlItem bowl && bowl.hasContent()) {
			BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath("mite", "bowl"))
					.ifPresent(empty -> cir.setReturnValue(new ItemStackTemplate(empty)));
		}
		// 铁族（R196 材质 iron）四件都是原版物品：水/岩浆/奶桶 → 空桶。
		// R196 经验瓶（canonical yc.bF）作为合成材料时留下普通玻璃瓶。
		if (self == Items.EXPERIENCE_BOTTLE) {
			cir.setReturnValue(new ItemStackTemplate(Items.GLASS_BOTTLE));
		}
	}
}
