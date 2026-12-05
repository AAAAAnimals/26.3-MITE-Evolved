package com.mite.world.map;

import com.mite.content.MiteBlockProperties;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 方块 → R196 地图色索引（{@code ake.q}）映射。
 *
 * <p>canonical 数据链：{@code abw.java:1134}
 * {@code return var4 == 0 ? akc.a : aqz.s[var4].cU;} —— 地图渲染（{@code yh.java:157}）
 * 拿方块材质 {@code akc}，再取该材质的 {@code map_color}（{@code akc.java:132}）。
 * 因此**颜色由材质决定，与方块本身的贴图无关**：矿石（{@code apr.java:5}
 * {@code super(par1, akc.stone, ...)}）全部是石头色，铁砧（{@code amv.java:12}
 * {@code super(par1, akc.g, ...)}）全部是金属色。
 *
 * <p>该表由脚本从 canonical 源码推导，不手写：
 * <ul>
 *   <li>{@code reference/single-port/audit/tools/map-derive/derive_map_colors.py}
 *       —— {@code ake.java}/{@code akc.java}/{@code aqz.java} + 各方块子类构造器 ⇒
 *       {@code r196_block_material.tsv}</li>
 *   <li>{@code reference/single-port/audit/tools/map-derive/emit_map_block_ake.py}
 *       —— 与 {@code data/mite/reference/port_to_r196_ids.tsv} 联表 ⇒ 本类读取的
 *       {@code data/mite/reference/map_block_ake.tsv}</li>
 * </ul>
 *
 * <p>{@link #NO_COLOUR} 对应 R196 里 {@code akc.map_color == null} 的材质（例如
 * {@code akc.java:102} {@code coal = new akc("coal")} 从未 {@code setMapColor}）。
 * R196 在 {@code yh.java:103} 用 {@code == ake.b} 判透明（null 不相等 ⇒ 当作不透明），
 * 在 {@code yh.java:157} 直接解引用 {@code var42.q} ⇒ 该方块成为主色时**空指针崩溃**。
 * 端口不复现崩溃：主色为 {@code NO_COLOUR} 时该像素不写（保留旧值），缺口登记在
 * {@code reference/single-port/audit/BLOCKER-MAP-SUBSYSTEM-20261025.md}。
 */
public final class MiteMapColors {
    /** R196 {@code akc.map_color == null}：有材质但无地图色。 */
    public static final int NO_COLOUR = -1;

    private static final String RESOURCE = "/data/mite/reference/map_block_ake.tsv";
    private static volatile Map<Block, Integer> byBlock;
    private static volatile int[] indexByBlockId;
    private static volatile int[] canonicalByBlockId;

    /** Existing map_block_ake.tsv column 1 supplies the canonical histogram order. */
    public static int[] canonicalIdsByModernId() {
        int[] result = canonicalByBlockId;
        if (result != null) return result;
        synchronized (MiteMapColors.class) {
            if (canonicalByBlockId != null) return canonicalByBlockId;
            result = new int[BuiltInRegistries.BLOCK.size()];
            Arrays.fill(result, -1);
            for (int modern = 0; modern < result.length; modern++) {
                final Block block = BuiltInRegistries.BLOCK.get(modern).orElseThrow().value();
                if (block.defaultBlockState().isAir()) result[modern] = 0;
            }
            try (InputStream in = MiteMapColors.class.getResourceAsStream(RESOURCE)) {
                if (in == null) throw new IllegalStateException("Missing canonical map block IDs: " + RESOURCE);
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (line.isEmpty() || line.charAt(0) == '#') continue;
                        final String[] parts = line.split("\t");
                        if (parts.length < 3) continue;
                        final Identifier id = Identifier.parse(parts[0]);
                        if (!BuiltInRegistries.BLOCK.containsKey(id)) continue;
                        final int canonical = Integer.parseInt(parts[1]);
                        if (canonical < 1 || canonical >= 256)
                            throw new IllegalStateException("Invalid canonical map block ID: " + line);
                        result[BuiltInRegistries.BLOCK.getId(BuiltInRegistries.BLOCK.getValue(id))] = canonical;
                    }
                }
            } catch (IOException broken) {
                throw new IllegalStateException("Cannot read canonical map block IDs", broken);
            }
            canonicalByBlockId = result;
            return result;
        }
    }

    private MiteMapColors() {
    }

    /** 方块状态的地图色索引；未登记返回 {@link #NO_COLOUR}。 */
    public static int indexOf(final BlockState state) {
        return indexOf(state.getBlock());
    }

    /** 方块的地图色索引；未登记返回 {@link #NO_COLOUR}。 */
    public static int indexOf(final Block block) {
        final Integer index = table().get(block);
        return index == null ? NO_COLOUR : index;
    }

    /**
     * 按方块注册 id 取地图色索引；供 {@code yh.java:100-129} 的 {@code int[] var24} 直方图使用
     * （R196 直方图下标就是方块 id）。
     */
    public static int indexOfId(final int blockId) {
        final int[] table = idTable();
        return blockId >= 0 && blockId < table.length ? table[blockId] : NO_COLOUR;
    }

    /** 按方块注册 id 判定是否液体材质（{@code yh.java:116} {@code aqz.s[id].cU.d()}）。 */
    public static boolean isLiquidId(final int blockId) {
        return BuiltInRegistries.BLOCK.get(blockId)
                .map(holder -> MiteBlockProperties.liquid(holder.value().defaultBlockState()))
                .orElse(false);
    }

    /** R196 {@code aqz.s[id].cU.map_color == ake.b}（{@code yh.java:103}）：透明判定。 */
    public static boolean isTransparent(final int index) {
        return index == MiteMapPalette.TRANSPARENT;
    }

    /** R196 {@code var42 == ake.n}（{@code yh.java:158}）：水色判定。 */
    public static boolean isWater(final int index) {
        return index == MiteMapPalette.WATER;
    }

    /** R196 {@code aqz.s[id].cU.d()}（{@code akc.java:192-194}）：材质是否液体。 */
    public static boolean isLiquid(final BlockState state) {
        return MiteBlockProperties.liquid(state);
    }

    /** 是否有可写的地图色（{@code NO_COLOUR} 时 R196 会崩溃，端口跳过写入）。 */
    public static boolean hasColour(final int index) {
        return index != NO_COLOUR;
    }

    private static int[] idTable() {
        int[] table = indexByBlockId;
        if (table != null) {
            return table;
        }
        synchronized (MiteMapColors.class) {
            if (indexByBlockId == null) {
                final int size = BuiltInRegistries.BLOCK.size();
                final int[] built = new int[size];
                Arrays.fill(built, NO_COLOUR);
                for (final Map.Entry<Block, Integer> entry : table().entrySet()) {
                    final int id = BuiltInRegistries.BLOCK.getId(entry.getKey());
                    if (id >= 0 && id < size) {
                        built[id] = entry.getValue();
                    }
                }
                indexByBlockId = built;
            }
            return indexByBlockId;
        }
    }

    private static Map<Block, Integer> table() {
        Map<Block, Integer> local = byBlock;
        if (local != null) {
            return local;
        }
        synchronized (MiteMapColors.class) {
            if (byBlock == null) {
                byBlock = load();
            }
            return byBlock;
        }
    }

    private static Map<Block, Integer> load() {
        final Map<Block, Integer> map = new IdentityHashMap<>();
        final InputStream in = MiteMapColors.class.getResourceAsStream(RESOURCE);
        if (in == null) {
            return map;
        }
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty() || line.charAt(0) == '#') {
                    continue;
                }
                final String[] parts = line.split("\t");
                if (parts.length < 3) {
                    continue;
                }
                final Identifier id;
                try {
                    id = Identifier.parse(parts[0]);
                } catch (final RuntimeException broken) {
                    continue;
                }
                final Block block = BuiltInRegistries.BLOCK.getValue(id);
                if (block == null) {
                    continue;
                }
                final int index;
                try {
                    index = Integer.parseInt(parts[2]);
                } catch (final NumberFormatException broken) {
                    continue;
                }
                map.put(block, index);
            }
        } catch (final IOException broken) {
            // 表缺失时按"无颜色"处理，绝不静默近似成别的颜色。
        }
        return map;
    }
}
