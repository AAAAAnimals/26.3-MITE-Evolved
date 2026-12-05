package com.mite.world.map;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.minecraft.world.level.Level;

/**
 * R196 服务端地图/世界地图配置（{@code is.java:208-227} + {@code :853}）。
 *
 * <p>canonical：{@code default_world_map_size = ls.a(p.a("default-map-size", 4096), 256, 16384)}
 * （{@code is.java:208}）、{@code setServerSideMapping(tournament_type != open && p.a("enable-mapping", true))}
 * （{@code is.java:213}）。端口没有锦标赛系统，因此取 {@code enable-mapping} 一项（默认 true）等价建模。
 *
 * <p>时间换算（{@code abw.java:5214-5220} / {@code :1663-1669}）：
 * {@code getDayOfWorld = (int)((totalTime + 6000) / 24000) + 1}、
 * {@code getAdjustedTimeOfDay = (timeOfDay + 6000) % 24000}。
 */
public final class MiteMappingConfig {
    public static final String DEFAULT_MAP_SIZE_KEY = "default-map-size";
    public static final String ENABLE_MAPPING_KEY = "enable-mapping";
    public static final int DEFAULT_MAP_SIZE = 4096;
    public static final int MIN_MAP_SIZE = 256;
    public static final int MAX_MAP_SIZE = 16384;

    private static volatile Properties properties;
    private static boolean logged;

    private MiteMappingConfig() {
    }

    private static Properties properties() {
        Properties local = properties;
        if (local != null) {
            return local;
        }
        synchronized (MiteMappingConfig.class) {
            if (properties == null) {
                final Properties loaded = new Properties();
                final Path path = Path.of("server.properties");
                if (Files.exists(path)) {
                    try (InputStream in = Files.newInputStream(path)) {
                        loaded.load(in);
                    } catch (final IOException e) {
                        // 读不到就用默认值，与 R196 PropertyManager 缺失键的行为一致。
                    }
                }
                properties = loaded;
            }
            return properties;
        }
    }

    /** {@code is.java:208-211}：{@code default-map-size} 夹在 [256, 16384]。 */
    public static int defaultWorldMapSize() {
        final String raw = properties().getProperty(DEFAULT_MAP_SIZE_KEY);
        int size = DEFAULT_MAP_SIZE;
        if (raw != null) {
            try {
                size = Integer.parseInt(raw.trim());
            } catch (final NumberFormatException e) {
                size = DEFAULT_MAP_SIZE;
            }
        }
        if (size < MIN_MAP_SIZE) {
            size = MIN_MAP_SIZE;
        }
        if (size > MAX_MAP_SIZE) {
            size = MAX_MAP_SIZE;
        }
        return size;
    }

    /** {@code is.java:213}（端口无锦标赛 ⇒ 只看 {@code enable-mapping}）。 */
    public static boolean serverSideMappingEnabled() {
        final String raw = properties().getProperty(ENABLE_MAPPING_KEY);
        return raw == null || Boolean.parseBoolean(raw.trim());
    }

    /** {@code is.java:214-227} 的启动日志（只打一次）。 */
    public static void logOnce() {
        if (logged) {
            return;
        }
        synchronized (MiteMappingConfig.class) {
            if (logged) {
                return;
            }
            logged = true;
            if (serverSideMappingEnabled()) {
                final int size = defaultWorldMapSize();
                org.slf4j.LoggerFactory.getLogger(MiteMappingConfig.class).info(
                        "Mapping enabled, default map size is {}x{} ({}MB of memory)",
                        size, size, size * size * 4 / 1024 / 1024);
            } else {
                org.slf4j.LoggerFactory.getLogger(MiteMappingConfig.class).info("Mapping disabled");
            }
        }
    }

    /** {@code abw.java:5214-5216} {@code getDayOfWorld(long unadjusted_tick)}。 */
    public static int dayOfWorld(final Level level) {
        return (int) ((level.getGameTime() + 6000L) / 24000L) + 1;
    }

    /**
     * {@code abw.java:1663-1669} {@code getAdjustedTimeOfDay()} = {@code (timeOfDay + 6000) % 24000}。
     *
     * <p>26.3 已经没有 `getDayTime()`，一天内的时间由 {@code WorldClocks} 提供；
     * {@code Level.getOverworldClockTime()} 返回主世界钟的累计 tick（等价的 dayTime），
     * 因此取模后与 R196 完全一致。
     */
    public static int adjustedTimeOfDay(final Level level) {
        return (int) ((level.getOverworldClockTime() % 24000L + 6000L) % 24000L);
    }
}
