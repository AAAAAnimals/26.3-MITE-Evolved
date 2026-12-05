package com.mite.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 主窗整合件（parent-owned）：R196 钓鱼 tick 接管（F-0674 / F-0682）所需的宿主私有成员入口。
 *
 * <p>宿主证据（{@code reference/mc-26.3-src/net/minecraft/world/entity/projectile/FishingHook.java}）：
 * <ul>
 *   <li>{@code :252 private boolean shouldStopFishing(final Player owner)} —— 私有，需 {@link Invoker}。</li>
 *   <li>{@code :291 private void setHookedEntity(final @Nullable Entity hookedIn)} —— 私有，需 {@link Invoker}。</li>
 *   <li>{@code :541 public @Nullable Entity getHookedIn()} —— <b>已存在公开 getter，不需要额外 Accessor</b>。</li>
 *   <li>{@code :69 private @Nullable Entity hookedIn} —— 亦可 {@code @Shadow}（现有
 *       {@code R196WormFishingBaitMixin:21} 已如此做）。</li>
 * </ul>
 *
 * <p>本类只暴露入口，不含任何行为；具体 R196 时序由 {@code ul.java:123-166} 与
 * {@code ul.java:296-352} 的实现（{@code MiteFishingBite}）承担。
 */
@Mixin(FishingHook.class)
public interface R196FishingHookInvoker {
    @Invoker("shouldStopFishing")
    boolean mite$shouldStopFishing(Player owner);

    @Invoker("setHookedEntity")
    void mite$setHookedEntity(Entity hookedIn);
}
