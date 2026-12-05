package com.mite.mixin;

import com.mite.content.MiteDamageSources;
import com.mite.content.MiteFurnaceSizzle;
import com.mite.content.MiteItemDissolve;
import com.mite.content.MiteSmelting;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 ItemEntity fire damage: douse fire-capable drops first, then apply food cooking in fire (canonical
 * {@code ss.attackEntityFrom:375-462} + {@code xx.getItemProducedWhenDestroyed:114-124}).
 *
 * <pre>
 * ss:416-462  if (damage.isFireDamage() && item instanceof xx) {
 *                xx item_food = (xx)item;
 *                if (item_food.getCookedItem() != null || item_food.getUncookedItem() != null) {
 *                   if (item_food.getCookedItem() != null) { …try_extinguish_by_items 排程（未接，登记）… }
 *                   this.cooking_progress += damage.getAmount() * 3.0F;          // :438
 *                   if (this.cooking_progress >= 100.0F) {                       // :439
 *                      ye cooked = item.getItemProducedWhenDestroyed(item_stack, damage.getSource());   // :440 → xx:114-124
 *                      if (cooked == null) { this.x(); return destroyed; }        // :441-444
 *                      if (item instanceof ItemMeat) play("imported.random.sizzle", 1.0F, 1.0F);        // :446-448
 *                      this.a(cooked);                                           // :450（替换栈 ⇒ :636 进度归零）
 *                      …按 cooked.getExperienceReward() 拆 XP 球…                    // :451-457（oa.a 分块）
 *                      return result.setEntityWasAffected();                      // :460（不销毁、不再受伤）
 *                   }
 *                }
 *             }
 *             …否则走原版：this.d -= damage.getAmount()（:464-466 正常扣血）
 * </pre>
 *
 * <p><b>承载</b>：现代 `ItemEntity.hurtServer(ServerLevel, DamageSource, float):287`（`final`，可注入）+
 * `ItemEntity.setItem(ItemStack)`（进度归零 = canonical `:636`）。熟食映射与经验表**复用** {@link MiteSmelting}
 * （`yc:1787-1795` = 9 对，与熔炉表同源，不新增数值）。音效复用 {@link MiteFurnaceSizzle#SIZZLE}（原包字节已核）。
 *
 * <p><b>登记（近似/未接）</b>：① canonical `:420-435` 的 `try_extinguish_by_items` 邻火排程未接（属 A13 火机制批）；
 * ② `oa.a(xp)` 的 XP 分块粒度以 {@code ExperienceOrb.award} 整体发放近似；③ canonical 的 `setEntityWasAffected`
 * 语义（「被影响但不销毁」）以返回 `false`（不受本次伤害）表达；④ 进度为**运行期**状态（canonical `cooking_progress`
 * 亦不落 NBT）。
 */
@Mixin(ItemEntity.class)
public class R196ItemEntityCookingMixin {
	/** canonical {@code ss:7 cooking_progress}（运行期，不落 NBT）。 */
	@Unique
	private float mite$cookingProgress;

	/** canonical {@code ss:636}：替换物品栈时进度归零。 */
	@Inject(method = "setItem", at = @At("TAIL"))
	private void mite$r196ResetCookingProgress(ItemStack stack, CallbackInfo ci) {
		this.mite$cookingProgress = 0.0F;
	}

	/**
	 * canonical {@code ss:416-462}：火焰伤害累计烹煮进度；达 100 ⇒ 换成熟食（+ 肉声 + XP），不再受伤。
	 *
	 * <p><b>岩浆必须先被排除</b>：canonical 的烹煮支在 {@code ss:415} 的 {@code else if} 里，而
	 * {@code ss:375-377} 的 {@code damage.isLavaDamage() && isHarmedByLava()} 在它**之前**就
	 * {@code return this.destroyItem(...)} —— 岩浆里的食物是**销毁**，不是烤熟。
	 * 现代 {@code DamageTypeTags.IS_FIRE} 含 {@code minecraft:lava}（26.3
	 * {@code data/minecraft/tags/damage_type/is_fire.json}），故这里显式排除岩浆伤害。
	 */
	@Inject(method = "hurtServer", at = @At(value = "FIELD",
			target = "Lnet/minecraft/world/entity/item/ItemEntity;health:I", opcode = 180, ordinal = 0), cancellable = true)
	private void mite$r196CookInFire(ServerLevel level, DamageSource source, float damage,
			CallbackInfoReturnable<Boolean> cir) {
		if (!source.is(DamageTypeTags.IS_FIRE) || MiteDamageSources.isLavaDamage(source)) {
			return;   // ss:416 `damage.isFireDamage()`；岩浆走 ss:375-377（MiteItemDissolve.destroyInLava）
		}

		ItemEntity self = (ItemEntity) (Object) this;
		ItemStack raw = self.getItem();
		if (MiteItemDissolve.canDouseFire(raw)) {
			MiteItemDissolve.destroyInFire(level, self);
			cir.setReturnValue(true);
			return;
		}
		ItemStack cooked = MiteSmelting.cookedByFire(raw);

		boolean hasCookedPeer = !cooked.isEmpty();
		if (!hasCookedPeer && !MiteSmelting.hasUncookedPeer(raw)) {
			return; // ss:418: neither raw nor cooked peer: generic damage.
		}
		if (!hasCookedPeer) {
			this.mite$cookingProgress += damage * 3.0F;
			if (this.mite$cookingProgress >= 100.0F) self.discard(); // xx:115-124 / yc:1554-1555
			cir.setReturnValue(false); // ss:460: never fall through to shared Health subtraction.
			return;
		}

		// ss:420-435：物品有熟食形态时，把周围 3×3 的火块排进世界操作队列。
		// canonical 用**绝对**世界 tick `(world.I()/10+1)*10`（不是相对延迟），到期那一 tick 才 perform；
		// allow_duplicates=false ⇒ type+xyz+tick 全等去重（BlockOperation:22-24）。
		// 坐标基准是物品所在方块（canonical getBlockPosX/Y/Z = 实体坐标取整），y 取物品自身 y。
		net.minecraft.core.BlockPos mite$itemPos = self.blockPosition();
		long mite$scheduledTick = (level.getGameTime() / 10L + 1L) * 10L;

		for (int mite$dx = -1; mite$dx <= 1; mite$dx++) {
			for (int mite$dz = -1; mite$dz <= 1; mite$dz++) {
				net.minecraft.core.BlockPos mite$firePos = new net.minecraft.core.BlockPos(
						mite$itemPos.getX() + mite$dx, mite$itemPos.getY(), mite$itemPos.getZ() + mite$dz);
				if (level.getBlockState(mite$firePos).is(net.minecraft.world.level.block.Blocks.FIRE)) {
					com.mite.content.MiteBlockOperationQueue.add(level,
							com.mite.content.MiteBlockOperationQueue.Type.try_extinguish_by_items,
							mite$firePos.getX(), mite$firePos.getY(), mite$firePos.getZ(), mite$scheduledTick, false);
				}
			}
		}
		this.mite$cookingProgress += damage * 3.0F;   // ss:438

		if (this.mite$cookingProgress < 100.0F) {
			cir.setReturnValue(false); // ss:438-460: specialized branch never subtracts Health.
			return;
		}

		self.setItem(cooked);   // ss:450（canonical `ss:449` 保 count；setItem 亦触发 :636 归零）

		if (MiteSmelting.isMeat(raw)) {
			// ss:446-448：`item instanceof ItemMeat` ⇒ `imported.random.sizzle`（原包 sizzle.ogg 已核）
			level.playSound(null, self.getX(), self.getY(), self.getZ(), MiteFurnaceSizzle.SIZZLE,
					SoundSource.NEUTRAL, 1.0F, 1.0F);
		}

		int xp = MiteSmelting.experienceReward(cooked, cooked.getCount());   // ss:451 `cooked_item_stack.getExperienceReward()`

		if (xp > 0) {
			ExperienceOrb.award(level, self.position(), xp);   // ss:452-457（oa.a 分块 ⇒ 登记②）
		}

		cir.setReturnValue(false);   // ss:460「被影响但不销毁」⇒ 不受本次伤害（不再扣血）
	}
}
