package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.stats.Stat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * R196 General 统计页（A-03 P1 + P2）：只保留 R196 的 General 条目，并按 R196 顺序排列。
 *
 * <p>R196 `la.java:13-35` 每条的 `new kr(...).h().g()` 在 `kr.g()`（`kr.java:11-15`）里
 * `la.c.add(this)`，所以 `la.c`（`awu.a():13-15` 的 `size()` / `:38` 的 `get(i)`）的顺序
 * 就是声明顺序，从 1000 起：startGame / createWorld / loadWorld / joinMultiplayer / leaveGame /
 * playOneMinute / 距离类 2000-2008 / jump / drop / 2020-2025。
 *
 * <p>1000-1003 四条会话统计在 26.3 无对应 `minecraft:` stat id，由 A-03 PART2 注册为
 * `mite:session_*`（`MiteSessionStats.register()`，同时预建 `Stat` 实例，0 值也成行）；
 * 1004 `stat.leaveGame` 即现代 `minecraft:leave_game`。
 *
 * <p>`dive_one_cm`（R196 2005）在现代没有独立 ID，语义落在 `walk_under_water_one_cm`。
 */
@Mixin(targets = "net.minecraft.client.gui.screens.achievement.StatsScreen$GeneralStatisticsList")
public abstract class R196StatisticsGeneralMixin {
	/** R196 `la.java:13-35` 的 `la.c` 顺序（1000-1004 → 1100 → 2000-2025），用完整 id 表达跨命名空间。 */
	private static final List<String> MITE_GENERAL_ORDER = List.of(
			// canonical la.f..j（kr(...).h().g() 入 la.c 的顺序 = 声明顺序）
			"mite:session_start_game",      // la.java:13  1000 stat.startGame
			"mite:session_create_world",    // la.java:14  1001 stat.createWorld
			"mite:session_load_world",      // la.java:15  1002 stat.loadWorld
			"mite:session_join_multiplayer",// la.java:16  1003 stat.joinMultiplayer
			"minecraft:leave_game",         // la.java:17  1004 stat.leaveGame
			"minecraft:play_time",          // la.java:18  1100 stat.playOneMinute
			"minecraft:walk_one_cm",        // la.java:19  2000
			"minecraft:swim_one_cm",        // la.java:20  2001
			"minecraft:fall_one_cm",        // la.java:21  2002
			"minecraft:climb_one_cm",       // la.java:22  2003
			"minecraft:fly_one_cm",         // la.java:23  2004
			"minecraft:walk_under_water_one_cm", // la.java:24 2005 diveOneCm 的现代落点
			"minecraft:minecart_one_cm",    // la.java:25  2006
			"minecraft:boat_one_cm",        // la.java:26  2007
			"minecraft:pig_one_cm",         // la.java:27  2008
			"minecraft:jump",               // la.java:28  2010
			"minecraft:drop",               // la.java:29  2011
			"minecraft:damage_dealt",       // la.java:30  2020
			"minecraft:damage_taken",       // la.java:31  2021
			"minecraft:deaths",             // la.java:32  2022
			"minecraft:mob_kills",          // la.java:33  2023
			"minecraft:player_kills",       // la.java:34  2024
			"minecraft:fish_caught");       // la.java:35  2025

	@ModifyExpressionValue(method = "<init>", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/stats/StatType;iterator()Ljava/util/Iterator;"), require = 1)
	private Iterator<Stat<Identifier>> mite$filterModernGeneralStats(Iterator<Stat<Identifier>> original) {
		// A-03 P4：本迭代器在任何 addEntry 之前取出 ⇒ 在此清零行序号（awu.a 的 par1 从 0 起）。
		com.mite.client.R196GeneralStatsRowIndex.reset();
		ArrayList<Stat<Identifier>> filtered = new ArrayList<>();
		while (original.hasNext()) {
			Stat<Identifier> stat = original.next();
			if (MITE_GENERAL_ORDER.contains(stat.getValue().toString())) {
				filtered.add(stat);
			}
		}
		// Stable sort: the modern iterator order is registration order, R196's is la.c order.
		filtered.sort(Comparator.comparingInt(stat -> MITE_GENERAL_ORDER.indexOf(stat.getValue().toString())));
		return filtered.iterator();
	}
	/** A-03 P4：awu.java ctor 行高 10（宿主 StatsScreen.java:178 为 14）。 */
	@org.spongepowered.asm.mixin.injection.ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ObjectSelectionList;<init>(Lnet/minecraft/client/Minecraft;IIII)V"), index = 4)
	private static int mite$r196RowHeight(int h) {
		return 10;
	}
}
