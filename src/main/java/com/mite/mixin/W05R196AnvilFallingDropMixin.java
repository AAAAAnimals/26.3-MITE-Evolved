package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteAnvilBlock;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** sr:160-184: preserve real damage and custom name on each existing failed-landing/timeout drop. */
@Mixin(FallingBlockEntity.class)
public abstract class W05R196AnvilFallingDropMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/item/FallingBlockEntity;spawnAtLocation(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/ItemLike;)Lnet/minecraft/world/entity/item/ItemEntity;"))
    private ItemEntity mite$r196AnvilDrop(FallingBlockEntity self, ServerLevel level, ItemLike resource,
            Operation<ItemEntity> original) {
        if (!(self.getBlockState().getBlock() instanceof MiteAnvilBlock)) return original.call(self, level, resource);
        ItemStack stack = new ItemStack(resource);
        if (self.blockData != null) {
            stack.setDamageValue(self.blockData.getIntOr("damage", 0));
            self.blockData.read("CustomName", net.minecraft.network.chat.ComponentSerialization.CODEC)
                    .ifPresent(name -> stack.set(DataComponents.CUSTOM_NAME, name));
        }
        return self.spawnAtLocation(level, stack, 0.0F);
    }
}
