package com.mite.world.map;

/**
 * MITE R196 地图调色板。
 *
 * <p>canonical：{@code reference/MITE-R196-verified-src/ake.java:3-31}
 * —— 28 个 {@code ake} 常量，索引即 {@code ake.q}（{@code ake.java:33} 的字段），
 * RGB 即 {@code ake.p}（{@code ake.java:32} 的字段）。R196 把「调色板索引 &lt;&lt; 2 |
 * 明暗」写进 {@code ali.e}（{@code yh.java:176}：{@code (byte)(var36 * 4 + var39)}），
 * 客户端再按 {@code avv.java:22-43} 还原成 ARGB 像素。
 *
 * <p>本类只做数值搬运，不改写任何语义：索引 0 是 {@code ake.b}（空气/透明），
 * 索引 12 是 {@code ake.n}（水），两者在 {@code yh.java:103}、{@code yh.java:158}
 * 有特殊判定，故单独开常量。
 */
public final class MiteMapPalette {
    /** {@code ake.b}：透明/空气（{@code ake.java:3}，RGB 0）。 */
    public static final int TRANSPARENT = 0;
    /** {@code ake.n}：水（{@code ake.java:10} 之后的第 13 项，RGB 4210943）。 */
    public static final int WATER = 12;
    /** {@code ake.a} 数组长度（{@code ake.java:2}：{@code new ake[32]}）。 */
    public static final int MAX_INDEX = 31;
    /** 已定义的调色板项数量（{@code ake.java:3-30}，索引 0..27）。 */
    public static final int DEFINED = 28;

    /** {@code ake.java:3-30} 的 {@code (index, RGB)} 全表，下标 = {@code ake.q}。 */
    private static final int[] RGB = {
        0,          // 0  ake.b             ake.java:3
        8368696,    // 1  ake.c             ake.java:4
        16247203,   // 2  ake.d             ake.java:5
        10987431,   // 3  ake.e             ake.java:6
        16711680,   // 4  ake.f             ake.java:7
        10526975,   // 5  ake.g             ake.java:8
        10987431,   // 6  ake.h             ake.java:9
        31744,      // 7  ake.i             ake.java:10
        16777215,   // 8  ake.j             ake.java:11
        10791096,   // 9  ake.k             ake.java:12
        12020271,   // 10 ake.l             ake.java:13
        7368816,    // 11 ake.m             ake.java:14
        4210943,    // 12 ake.n             ake.java:15
        6837042,    // 13 ake.o             ake.java:16
        10970880,   // 14 ake.copperColor   ake.java:17
        13092807,   // 15 ake.silverColor   ake.java:18
        10983168,   // 16 ake.goldColor     ake.java:19
        10991559,   // 17 ake.mithrilColor  ake.java:20
        3090231,    // 18 ake.adamantiumColor ake.java:21
        10854039,   // 19 ake.rustedIronColor ake.java:22
        3787611,    // 20 ake.emeraldColor  ake.java:23
        6938586,    // 21 ake.diamondColor  ake.java:24
        13708051,   // 22 ake.redstoneColor ake.java:25
        3549776,    // 23 ake.obsidianColor ake.java:26
        7288372,    // 24 ake.netherrackColor ake.java:27
        12999733,   // 25 ake.leatherColor  ake.java:28
        15394014,   // 26 ake.quartzColor   ake.java:29
        10331545,   // 27 ake.ancientMetalColor ake.java:30
    };

    /**
     * 明暗倍率，下标 = 打包字节的 {@code & 3}。
     *
     * <p>canonical：{@code avv.java:29-37} —— {@code short var8 = 220}；{@code var7 == 2} ⇒ 255；
     * {@code var7 == 0} ⇒ 180；其余（含 3）保持 220。注意与 26.3 的
     * {@code MapColor.Brightness.LOWEST = 135} 不同：R196 不产生 3（{@code yh.java:146-167}
     * 只会写 0/1/2），故 3 号槽位按 R196 落到 220。
     */
    private static final int[] BRIGHTNESS = {180, 220, 255, 220};

    private MiteMapPalette() {
    }

    /** {@code ake.a[index].p}（{@code ake.java:32}）。越界返回 0，与 R196 数组越界前语义一致。 */
    public static int rgb(final int index) {
        return index >= 0 && index < DEFINED ? RGB[index] : 0;
    }

    /** 打包字节里的调色板索引：R196 {@code avv.java:24,27} 的 {@code var5 / 4}。 */
    public static int indexOf(final byte packed) {
        return (packed & 0xFF) / 4;
    }

    /** 打包字节里的明暗档：R196 {@code avv.java:28} 的 {@code var5 & 3}。 */
    public static int brightnessOf(final byte packed) {
        return packed & 3;
    }

    /** 打包字节构造：R196 {@code yh.java:176} 的 {@code (byte)(index * 4 + brightness)}。 */
    public static byte pack(final int index, final int brightness) {
        return (byte) (index * 4 + (brightness & 3));
    }

    /**
     * 单像素 ARGB。
     *
     * <p>canonical：{@code avv.java:22-43}。
     * <ul>
     *   <li>索引 0（{@code var5 / 4 == 0}）：{@code ((var4 + var4 / 128 & 1) * 8 + 16) << 24}
     *       —— 位置相关的半透明棋盘格，{@code var4} 是纹理内的线性下标（{@code x + y * 128}）。</li>
     *   <li>其余：{@code 0xFF000000 | r*mult/255 << 16 | g*mult/255 << 8 | b*mult/255}。</li>
     * </ul>
     */
    public static int argb(final byte packed, final int pixelIndex) {
        final int index = indexOf(packed);
        if (index == 0) {
            return ((pixelIndex + pixelIndex / 128 & 1) * 8 + 16) << 24;
        }
        final int rgb = rgb(index);
        final int mult = BRIGHTNESS[brightnessOf(packed) & 3];
        final int r = (rgb >> 16 & 0xFF) * mult / 255;
        final int g = (rgb >> 8 & 0xFF) * mult / 255;
        final int b = (rgb & 0xFF) * mult / 255;
        return 0xFF000000 | r << 16 | g << 8 | b;
    }
}
