package com.mite.content;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * R196 会话类统计（canonical {@code la.java:13-17}）——A-03 PART2。
 *
 * <p>canonical 定义（`reference/MITE-R196-verified-src/la.java`）：
 * <pre>
 * la.java:13  public static ku f = new kr(1000, "stat.startGame").h().g();
 * la.java:14  public static ku g = new kr(1001, "stat.createWorld").h().g();
 * la.java:15  public static ku h = new kr(1002, "stat.loadWorld").h().g();
 * la.java:16  public static ku i = new kr(1003, "stat.joinMultiplayer").h().g();
 * la.java:17  public static ku j = new kr(1004, "stat.leaveGame").h().g();
 * </pre>
 *
 * <p>递增点（canonical 逐行）：
 * <ul>
 *   <li>startGame：`atv.java:1884` 载入世界时 {@code this.y.a(la.f, 1)}；`atv.java:1914` 置
 *       {@code increment_startGameStat_asap}，由 `bdi.java:106-109` 在客户端 tick 里对“本世界”再 +
 *       1 后清标志；联机登录时 `bdi.java:116-121` 亦对“本世界”+1。</li>
 *   <li>createWorld：`avb.java:198` 世界创建流程 {@code this.f.y.a(la.g, 1)}。</li>
 *   <li>loadWorld：`awh.java:141-142` 读档载入时 +1 并置 {@code increment_loadWorldStat_asap}，
 *       由 `bdi.java:111-114` 对“本世界”+1 后清标志。</li>
 *   <li>joinMultiplayer：`avn.java:383` 连接多人前置标志，`bcy.java:47` 连接成功清标志，
 *       由 `bdi.java:116-121` 全局 +1、本世界 i +1、本世界 f +1。</li>
 *   <li>leaveGame：`avm.java:35`（断开连接菜单）、`avy.java:61`、`GuiMITEDS.java:33` 退出前 +1。</li>
 * </ul>
 *
 * <p>接口适配（26.3 无客户端/全局统计文件，统计为“每玩家每世界”，见 `ServerStatsCounter`）：
 * <ol>
 *   <li>canonical 的 `la.f/g/h/i` 属于“这个存档”的统计视图（`bdi.incrementStatForThisWorldFromClient`），
 *       宿主等价物 = {@link ServerPlayer#awardStat(Identifier)}（写入本世界 {@code world/stats/<uuid>.json}
 *       并即时下发 {@code ClientboundAwardStatsPacket}）⇒ 在玩家登录时记到该玩家名下。</li>
 *   <li>createWorld / loadWorld 的判别沿用宿主自身的初始化标志：
 *       `MinecraftServer.createLevels` 里 `levelData.isInitialized()` 为假即新世界
 *       （`server/MinecraftServer.java:430-449`），由 {@code R196SessionStatsMixin} 在 HEAD 抓取。</li>
 *   <li>多人与单人判别用 {@link MinecraftServer#isSingleplayer()}（`MinecraftServer.java:1258`）；
 *       多人（含 LAN 客机）按 `bdi.java:116-121` 同时补记 startGame。</li>
 *   <li>已知结构偏差（登记于 BATCH 69）：host 无“客户端全局统计文件”与“退出到主菜单”事件，
 *       leaveGame 只能挂在服务端 DISCONNECT（含被踢/超时），且五个计数器都只在服务端存在。</li>
 * </ol>
 */
public final class MiteSessionStats {
    /** canonical la.java:13 `stat.startGame`。 */
    public static final Identifier START_GAME = Identifier.fromNamespaceAndPath("mite", "session_start_game");
    /** canonical la.java:14 `stat.createWorld`。 */
    public static final Identifier CREATE_WORLD = Identifier.fromNamespaceAndPath("mite", "session_create_world");
    /** canonical la.java:15 `stat.loadWorld`。 */
    public static final Identifier LOAD_WORLD = Identifier.fromNamespaceAndPath("mite", "session_load_world");
    /** canonical la.java:16 `stat.joinMultiplayer`。 */
    public static final Identifier JOIN_MULTIPLAYER = Identifier.fromNamespaceAndPath("mite", "session_join_multiplayer");
    // canonical la.java:17 `stat.leaveGame`（1004）不需要新 id：宿主 `minecraft:leave_game` 语义等价，
    // 由 `PlayerList.java:306` 在玩家移除时 +1（Stats.LEAVE_GAME），重复注册会导致统计页两行“Games Quit”。

    private static final Identifier[] ALL = {
            START_GAME, CREATE_WORLD, LOAD_WORLD, JOIN_MULTIPLAYER,
    };

    private static boolean registered;
    /** `MinecraftServer.createLevels` HEAD 抓到的“本次服务端启动是否新建世界”。 */
    private static boolean worldCreatedThisSession;

    private MiteSessionStats() {
    }

    /**
     * 注册五个自定义统计（`BuiltInRegistries.CUSTOM_STAT`）。canonical 的 `kr` 构造等价于
     * `Stats.CUSTOM.get(id, StatFormatter.DEFAULT)`；宿主里必须先进入 `CUSTOM_STAT` 注册表，
     * 否则存档写出/读入与 `ClientboundAwardStatsPacket` 的注册表编号都取不到该统计。
     */
    public static synchronized boolean register() {
        if (registered) {
            return true;
        }
        boolean ok = true;
        for (Identifier id : ALL) {
            try {
                if (!BuiltInRegistries.CUSTOM_STAT.containsKey(id)) {
                    Registry.register(BuiltInRegistries.CUSTOM_STAT, id, id);
                }
                // canonical `kr.g()`（kr.java:11-15）把条目加入 `la.c`，使统计页**静态**就有一行（值 0 也显示）。
                // 宿主等价：StatType.get 走 map.computeIfAbsent（stats/StatType.java:32-34）⇒ 这里先建实例，
                // 客户端 General 列表的 `StatType.iterator()`（StatsScreen$GeneralStatisticsList:<init>）才包含它。
                net.minecraft.stats.Stats.CUSTOM.get(id, net.minecraft.stats.StatFormatter.DEFAULT);
            } catch (RuntimeException e) {
                ok = false;
                com.mite.MiteMod.LOGGER.error("[MITE] failed to register custom stat {}", id, e);
            }
        }
        registered = ok;
        if (ok) {
            com.mite.MiteMod.LOGGER.info("[MITE] R196 session stats registered: {}", (Object) ALL);
        }
        return ok;
    }

    public static boolean isRegistered() {
        return registered;
    }

    public static void setWorldCreatedThisSession(boolean value) {
        worldCreatedThisSession = value;
    }

    public static boolean isWorldCreatedThisSession() {
        return worldCreatedThisSession;
    }

    /**
     * 玩家登录。canonical `atv.java:1884`（载入世界即 +startGame）、`avb.java:198`（新建世界 +createWorld）、
     * `awh.java:141`（读档 +loadWorld）、`bdi.java:116-120`（多人：joinMultiplayer + startGame）。
     */
    public static void onJoin(ServerPlayer player, MinecraftServer server) {
        if (!registered) {
            return;
        }
        if (!server.isSingleplayer()) {
            award(player, JOIN_MULTIPLAYER);
            award(player, START_GAME);
            return;
        }
        award(player, START_GAME);
        award(player, worldCreatedThisSession ? CREATE_WORLD : LOAD_WORLD);
    }

    // canonical la.java:17 leaveGame（1004）不再单独计数：宿主 `PlayerList.java:306` 在玩家移除时
    // 已经 `player.awardStat(Stats.LEAVE_GAME)`，与 canonical `avm.java:35` / `avy.java:61` /
    // `GuiMITEDS.java:33` 的“退出前 +1”同一语义（结构偏差：被踢/超时也会 +1，已登记 BATCH 69）。

    private static void award(ServerPlayer player, Identifier id) {
        try {
            player.awardStat(id);
        } catch (RuntimeException e) {
            com.mite.MiteMod.LOGGER.warn("[MITE] failed to award session stat {} to {}", id, player.getUUID());
        }
    }
}
