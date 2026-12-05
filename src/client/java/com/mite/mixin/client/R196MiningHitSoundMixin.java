package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteMiningFeedback;
import com.mite.content.MiteToolStats;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.gen.Invoker;

/** R196 bdc:185-218: play a hit on every fourth damage tick, not on target acquisition. */
@Mixin(MultiPlayerGameMode.class)
public abstract class R196MiningHitSoundMixin {
    @Shadow private float destroyTicks;

    @WrapOperation(method = "lambda$startDestroyBlock$1", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;addBreakingBlockEffects(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Z)V"), require = 1)
    private void mite$noInitialFeedback(ClientLevel level, BlockPos pos, Direction direction,
            boolean sound, Operation<Void> original) {
    }

    /** R196 bdc:236-258: ignore count and damage, not quality or other stack data. */
    @WrapOperation(method = "sameDestroyTarget", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/item/ItemStack;isSameItemSameComponents(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z"), require = 1)
    private boolean mite$sameMiningTool(ItemStack selected, ItemStack initial, Operation<Boolean> original, BlockPos pos) {
        if (selected == initial || original.call(selected, initial)) return true;
        if (!selected.isEmpty() && !initial.isEmpty() && selected.getItem() == initial.getItem()
                && selected.getDamageValue() != initial.getDamageValue()) {
            ItemStack current = selected.copy();
            ItemStack previous = initial.copy();
            current.remove(DataComponents.DAMAGE);
            previous.remove(DataComponents.DAMAGE);
            if (original.call(current, previous)) return true;
        }
        var level = Minecraft.getInstance().level;
        if (level == null) return false;
        BlockState state = level.getBlockState(pos);
        return !MiteToolStats.isEffective(MiteToolStats.of(initial), state)
                && !MiteToolStats.isEffective(MiteToolStats.of(selected), state);
    }

    @WrapOperation(method = "continueDestroyBlock", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getDestroyProgress(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)F"), require = 1)
    private float mite$damageTickSound(BlockState state, Player player, BlockGetter getter,
            BlockPos pos, Operation<Float> original) {
        float damage = original.call(state, player, getter, pos);
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null && this.destroyTicks % 4.0F == 0.0F) {
            var sound = MiteMiningFeedback.hitSound(state);
            minecraft.level.playLocalSound(pos, sound.event(), SoundSource.BLOCKS, sound.volume(), sound.pitch(), false);
        }
        return damage;
    }
}
