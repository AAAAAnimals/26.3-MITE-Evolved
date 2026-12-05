package com.mite.mixin;

import com.mite.content.MiteBedPartnerBreak;
import com.mite.content.MiteBreakContext;
import com.mite.content.MiteEnchantData;
import com.mite.content.MiteSilkGlassEvent;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 精准采集玻璃时把破坏音换成石头声（canonical {@code bfl.java:2599-2606}）的服务端一半。
 *
 * <pre>
 * bfl:2600-2605  ard step_sound = block.cS; String break_sound = step_sound.a();
 *                if (was_silk_harvested &amp;&amp; "random.glass".equals(break_sound)) {
 *                   step_sound = aqz.y.cS;  break_sound = step_sound.a();   // aqz.y = 石头
 *                }
 * jw:139-145     data = block_id + (meta&lt;&lt;12); if (wasSilkHarvested()) data |= bit16; levelEvent(2001, ...)
 * </pre>
 *
 * <p>现代唯一的 2001 生产漏斗是 {@code Block.spawnDestroyByEntityParticles:513-515}
 * （{@code level.levelEvent(entity, 2001, pos, Block.getId(state))}），此处即 R196 {@code jw} 的等价位置：
 * 若破坏者是玩家、方块步声为玻璃（{@code SoundType.GLASS} ⇔ 原版音名 {@code random.glass}）、且手持物带精准采集，
 * 则改发 {@link MiteSilkGlassEvent#ID}（数据仍为状态 id），由客户端专属分派播石头声。
 *
 * <p>同一漏斗还承载另外两位（F-0710 的 1、3 号站点）：canonical {@code abw.java:1209-1218} 的
 * 「静音破坏（位 17）」与「非合法破坏（位 18）」同样编进 2001 数据。端口由 W02 的
 * {@link MiteBreakContext} 在进出破坏调用时携带这两位，本处读出后按位置位情况改发
 * {@link MiteSilkGlassEvent#ID_SUPPRESS_SOUND} / {@link MiteSilkGlassEvent#ID_NOT_LEGAL} /
 * {@link MiteSilkGlassEvent#ID_CRUSH_SILENT_NOT_LEGAL}（两位同时置位时只发一个组合事件，避免碎屑翻倍）。
 * 26.3 的 {@code state.spawnDestroyParticles} 之外，落沙压碎走的是 {@code Level.destroyBlock} ⇒ 同样经过本漏斗。
 */
@Mixin(Block.class)
public class R196SilkGlassBreakMixin {
	@Inject(method = "spawnDestroyByEntityParticles", at = @At("HEAD"), cancellable = true)
	private void mite$silkGlassSendsStoneSoundEvent(Level level, Entity entity, BlockPos pos, BlockState state, CallbackInfo ci) {
		if (level.isClientSide() || !(level instanceof ServerLevel serverLevel)) {
			return;
		}

		int data = Block.getId(state);
		// R196 bfl:2621-2633: only the clicked half plays the break sound.
		MiteBedPartnerBreak bed = MiteBedPartnerBreak.matching(level, pos, state);
		if (entity == null && bed != null && !bed.keep()) {
			// The breaker already draws these particles during client prediction.
			serverLevel.levelEvent(bed.player(), MiteSilkGlassEvent.ID_SUPPRESS_SOUND, pos, data);
			ci.cancel();
			return;
		}

		// 位 16：精准采集玻璃类方块 ⇒ 石头步声（jw.java:140-145 / bfl.java:2602-2605）。
		if (entity instanceof Player player
				&& state.getSoundType() == SoundType.GLASS
				&& MiteEnchantData.silkLevel(player.getMainHandItem()) > 0) {
			serverLevel.levelEvent(null, MiteSilkGlassEvent.ID, pos, data);
			ci.cancel();
			return;
		}

		// 位 17 / 位 18：静音破坏与非合法破坏。canonical 把两位一起编进同一条 2001 数据
		// （abw.java:1209-1218 的 silent / was_not_legal），这里按「置了哪几位」选 id；
		// 两位同时置位时发组合 id，避免客户端分派画两遍碎屑。
		boolean suppressSound = MiteBreakContext.suppressSound();
		boolean notLegal = MiteBreakContext.wasNotLegal();

		if (!suppressSound && !notLegal) {
			return;
		}

		int eventId = suppressSound && notLegal
				? MiteSilkGlassEvent.ID_CRUSH_SILENT_NOT_LEGAL
				: suppressSound ? MiteSilkGlassEvent.ID_SUPPRESS_SOUND : MiteSilkGlassEvent.ID_NOT_LEGAL;

		serverLevel.levelEvent(null, eventId, pos, data);
		ci.cancel();
	}
}
