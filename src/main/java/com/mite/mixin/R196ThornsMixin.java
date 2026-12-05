package com.mite.mixin;

import com.mite.content.MiteCurse;
import com.mite.content.MiteEnchantments;
import com.mite.player.MitePlayerData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.function.Consumer;

/** abh:18-48 / aaw:184-195: one maximum-level roll, first enchanted equipment item, caller RNG. */
@Mixin(EnchantmentHelper.class)
public abstract class R196ThornsMixin {
    @Inject(method = "doPostAttackEffectsWithItemSourceOnBreak", at = @At("HEAD"))
    private static void mite$thorns(ServerLevel level, Entity victim, DamageSource source,
            ItemStack weapon, Consumer<ItemStack> onBreak, CallbackInfo ci) {
        if (!(victim instanceof LivingEntity defender) || source.getEntity() == null) return;
        Entity attacker = source.getEntity();
        Entity direct = source.getDirectEntity();
        // uh uses the arrow's RNG but retaliates against its owner; tm/uf use attacker RNG.
        if (direct != attacker && !(direct instanceof AbstractArrow)) return;
        RandomSource random = (direct instanceof AbstractArrow arrow ? arrow : attacker).getRandom();
        EquipmentSlot[] slots = defender instanceof Player
                ? new EquipmentSlot[]{EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD}
                : new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
        int maximum = 0;
        ItemStack first = ItemStack.EMPTY;
        EquipmentSlot firstSlot = EquipmentSlot.CHEST;
        for (EquipmentSlot slot : slots) {
            ItemStack stack = defender.getItemBySlot(slot);
            int enchantment = MiteEnchantments.itemLevel(stack, "minecraft:thorns");
            if (enchantment > 0 && first.isEmpty()) { first = stack; firstSlot = slot; }
            maximum = Math.max(maximum, enchantment);
        }
        boolean activated = maximum > 0 && random.nextFloat() < 0.15F * maximum;
        if (activated) attacker.hurtServer(level, level.damageSources().thorns(defender),
                maximum > 10 ? maximum - 10 : 1 + random.nextInt(4));
        if (!first.isEmpty()) mite$wear(level, defender, first, firstSlot, activated ? 3 : 1);
    }

    /**
     * canonical {@code ye.tryDamageItem(nb,int,of)} 链（{@code ye.java:268-299} 数值层 + {@code :301-370} 结局层）。
     *
     * <p><b>顺序</b>：{@code :302} 耐久门 → {@code :325-333} 玩家创造模式早退、{@code equipment_decays_faster}
     * 诅咒翻倍 → {@code :270-283} 耐久附魔（{@code fraction * 0.75F} 逐点判定，**新建 Random** 而非世界随机源）
     * → {@code :285-287} 穿戴物防毁地板 → {@code :293-295} 写 damage，满值即 destroyed。
     *
     * <p><b>为什么这里的销毁分支对荆棘永不触发</b>：{@code abh.java:44/47} 传的是 {@code nb.j}
     * （{@code nb.java:13 new nb("generic")}，非 fire/lava/pepsin/acid），而荆棘只能附在胸甲
     * （{@code abh.java:52-54 canEnchantItem = ItemCuirass}、数据侧 {@code thorns.json}
     * {@code supported_items = #minecraft:enchantable/chest_armor}），故 {@code ye:310}
     * {@code prevent_destruction = owner.isWearing(this)} 保持 true，{@code :285-287} 把 damage 夹到
     * {@code max-1}，{@code :295} 的 {@code setItemWasDestroyed} 不可达。因此现代
     * {@code onEquippedItemBroken + shrink} 只是「已不可达路径」的等价兜底，不是可观测差异：
     * {@code ye:340-365} 的 {@code getItemProducedWhenDestroyed}/{@code convertOneOfHeldItem}/
     * 拾取门 在该链上都不需要。
     */
    @Unique private static void mite$wear(ServerLevel level, LivingEntity owner, ItemStack stack, EquipmentSlot slot, int amount) {
        // ye:301-335: creative before curse; unbreaking before the worn-item destruction floor.
        if (!stack.isDamageableItem() || owner instanceof Player player && player.isCreative()) return;
        if (owner instanceof Player player && ((MitePlayerData) player).mite$hasCurse(MiteCurse.EQUIPMENT_DECAYS_FASTER, true)) amount *= 2;
        float fraction = MiteEnchantments.levelFraction(stack, "minecraft:unbreaking", 5);
        if (fraction > 0.0F) {
            java.util.Random random = new java.util.Random();
            int pointsNegated = 0;
            float chance = fraction * 0.75F;
            for (int i = 0; i < amount; i++) if (random.nextFloat() < chance) pointsNegated++;
            amount -= pointsNegated;
        }
        if (slot.isArmor() && stack.getDamageValue() + amount >= stack.getMaxDamage())
            amount = stack.getMaxDamage() - stack.getDamageValue() - 1;
        if (amount <= 0) return;
        int next = stack.getDamageValue() + amount;
        stack.setDamageValue(next);
        if (next >= stack.getMaxDamage()) {
            owner.onEquippedItemBroken(stack, slot);
            stack.shrink(1);
            stack.setDamageValue(0);
        }
    }
}
