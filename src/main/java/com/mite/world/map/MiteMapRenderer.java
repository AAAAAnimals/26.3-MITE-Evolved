package com.mite.world.map;

import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import com.mite.content.MiteBlockProperties;

/**
 * R196 地图物品图像更新（{@code yh.java:40-199} 的逐行移植）。
 *
 * <p>现代 {@code MapItem.update}（{@code MapItem.java:88-201}）与本算法同一祖先，但被上游改过三处，
 * 因此端口**必须**整体接管而不能沿用：
 * <ol>
 *   <li>直方图：R196 按**方块 id** 计数（{@code yh.java:74} {@code int[] var24 = new int[256]}、
 *       {@code :129} {@code var24[var34]++}），现代按 {@code MapColor} 计数
 *       （{@code MapItem.java:117} {@code Multiset<MapColor>}）——同 id 不同地图像的方块在现代会被合并；
 *       最大者并列时 R196 取**更小 id**（{@code :138-143} 严格 {@code >}），现代取先入者（插入序）。</li>
 *   <li>取色：R196 取**方块材质**的 {@code ake}（{@code yh.java:157} {@code aqz.s[var32].cU.map_color}），
 *       现代取 {@code BlockState.getMapColor}。</li>
 *   <li>写回：R196 手写 {@code e[var13+var18*128]} 并逐列 {@code a(var13,min,max)} 标脏
 *       （{@code :174-195}）；端口用 {@code data.updateColor(x,y,packed)}（{@code MapItemSavedData.java:444}）
 *       完成等价标脏（接口适配，语义相同：只有真变化才扩脏矩形）。</li>
 * </ol>
 *
 * <p>其余全部照搬：列组 {@code (imgX & 15) == (step & 15)}（{@code :62}）、{@code 2^scale} 区域采样、
 * R196 高度图 {@code chunk.b()}（{@code adr.java:415} ← {@code adr.java:437-448} {@code calcHeightMapValue}：
 * 最高「不透明度 &gt; 0」方块 + 1）、向下探到非空气且地图色非透光的方块、液体柱深度、
 * 平均高度差分明暗 {@code (var29-var16)*4.0/(var6+4)}、水色分支、内外圆裁剪与棋盘去点。
 */
public final class MiteMapRenderer {
    /** {@code yh.java:42-43}：{@code short var4 = 128; short var5 = 128;} */
    private static final int MAP_SIZE = 128;

    private MiteMapRenderer() {
    }

    /**
     * {@code yh.java:40-199}。
     *
     * @param level  持有该地图数据的维度（{@code par1World}）
     * @param entity 持图实体（{@code par2Entity}，非玩家直接返回，{@code :41}）
     * @param data   地图存档数据（{@code par3MapData}）
     */
    public static void update(final Level level, final Entity entity, final MapItemSavedData data) {
        if (level.dimension() != data.dimension || !(entity instanceof Player player)) {   // yh.java:41
            return;
        }
        final int width = MAP_SIZE;                                                          // yh.java:42
        final int height = MAP_SIZE;                                                         // yh.java:43
        final int areaSize = 1 << data.scale;                                                // yh.java:44
        final int centerX = data.centerX;                                                    // yh.java:45
        final int centerZ = data.centerZ;                                                    // yh.java:46
        final int playerImgX = Mth.floor(player.getX() - centerX) / areaSize + width / 2;    // yh.java:47
        final int playerImgZ = Mth.floor(player.getZ() - centerZ) / areaSize + height / 2;   // yh.java:48
        int radius = 128 / areaSize;                                                         // yh.java:49
        if (level.dimensionType().hasCeiling()) {                                            // yh.java:50
            radius /= 2;                                                                     // yh.java:51-52
        }

        final MapItemSavedData.HoldingPlayer holding = data.getHoldingPlayer(player);        // yh.java:54
        if (holding.step >= 60 && !((MiteMapSurveyState) holding).mite$worldMapSurveyFinished()
                && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {   // yh.java:55-57
            ((MiteMapSurveyState) holding).mite$setWorldMapSurveyFinished(
                    MiteWorldMapHolder.survey(serverLevel, data.centerX, data.centerZ, 128, true) == 0);
        }
        holding.step++;                                                                      // yh.java:59

        final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        final int[] histogram = new int[BuiltInRegistries.BLOCK.size()];
        final int[] canonicalIds = MiteMapColors.canonicalIdsByModernId();
        final int[] canonicalCounts = new int[256 + histogram.length];
        final int[] representatives = new int[canonicalCounts.length];                     // yh.java:74
        final int dirtId = BuiltInRegistries.BLOCK.getId(Blocks.DIRT);                       // aqz.A（:85）
        final int stoneId = BuiltInRegistries.BLOCK.getId(Blocks.STONE);                     // aqz.y（:87）
        final int areaBlockCount = areaSize * areaSize;                                      // var6*var6

        for (int imgX = playerImgX - radius + 1; imgX < playerImgX + radius; imgX++) {        // yh.java:61
            if ((imgX & 15) != (holding.step & 15)) {                                        // yh.java:62
                continue;
            }
            int minDirtyRow = 255;                                                           // yh.java:63
            int maxDirtyRow = 0;                                                             // yh.java:64
            double previousAverageHeight = 0.0;                                              // yh.java:65

            for (int imgZ = playerImgZ - radius - 1; imgZ < playerImgZ + radius; imgZ++) {    // yh.java:67
                if (imgX < 0 || imgZ < -1 || imgX >= width || imgZ >= height) {              // yh.java:68
                    continue;
                }
                final int dx = imgX - playerImgX;                                            // yh.java:69
                final int dz = imgZ - playerImgZ;                                            // yh.java:70
                final boolean ditherBlack = dx * dx + dz * dz > (radius - 2) * (radius - 2); // yh.java:71
                final int areaMinX = (centerX / areaSize + imgX - width / 2) * areaSize;     // yh.java:72
                final int areaMinZ = (centerZ / areaSize + imgZ - height / 2) * areaSize;    // yh.java:73
                Arrays.fill(histogram, 0);                                                   // yh.java:74
                final LevelChunk chunk = level.getChunk(                                     // yh.java:75
                        SectionPos.blockToSectionCoord(areaMinX),
                        SectionPos.blockToSectionCoord(areaMinZ));
                if (chunk.isEmpty()) {                                                       // yh.java:76
                    continue;
                }

                final int localX = areaMinX & 15;                                            // yh.java:77
                final int localZ = areaMinZ & 15;                                            // yh.java:78
                int waterDepth = 0;                                                          // yh.java:79
                double averageHeight = 0.0;                                                  // yh.java:80
                if (level.dimensionType().hasCeiling()) {                                    // yh.java:81
                    int ceilingNoise = areaMinX + areaMinZ * 231871;                         // yh.java:82
                    ceilingNoise = ceilingNoise * ceilingNoise * 31287121 + ceilingNoise * 11; // yh.java:83
                    if ((ceilingNoise >> 20 & 1) == 0) {                                     // yh.java:84
                        histogram[dirtId] += 10;                                             // yh.java:85
                    } else {
                        histogram[stoneId] += 10;                                            // yh.java:87
                    }
                    averageHeight = 100.0;                                                   // yh.java:90
                } else {
                    for (int deltaX = 0; deltaX < areaSize; deltaX++) {                      // yh.java:92
                        for (int deltaZ = 0; deltaZ < areaSize; deltaZ++) {                  // yh.java:93
                            final int columnX = deltaX + localX;
                            final int columnZ = deltaZ + localZ;
                            int columnY = r196Height(chunk, columnX, columnZ, pos) + 1;      // yh.java:94
                            int blockId = 0;                                                 // yh.java:95
                            if (columnY > 1) {                                               // yh.java:96
                                boolean settled;                                             // yh.java:97
                                do {
                                    settled = true;                                          // yh.java:99
                                    blockId = blockIdAt(chunk, columnX, columnY - 1, columnZ, pos); // yh.java:100
                                    if (blockId == 0) {                                      // yh.java:101
                                        settled = false;                                     // yh.java:102
                                    } else if (columnY > 0 && blockId > 0
                                            && MiteMapColors.isTransparent(
                                                    MiteMapColors.indexOfId(blockId))) {      // yh.java:103
                                        settled = false;                                     // yh.java:104
                                    }
                                    if (!settled) {                                          // yh.java:107
                                        if (--columnY <= 0) {                                // yh.java:108
                                            break;
                                        }
                                        blockId = blockIdAt(chunk, columnX, columnY - 1, columnZ, pos); // yh.java:112
                                    }
                                } while (columnY > 0 && !settled);                           // yh.java:114

                                if (columnY > 0 && blockId != 0
                                        && MiteMapColors.isLiquidId(blockId)) {               // yh.java:116
                                    int waterY = columnY - 1;                                // yh.java:117
                                    int belowId;                                             // yh.java:120
                                    do {
                                        belowId = blockIdAt(chunk, columnX, waterY--, columnZ, pos); // yh.java:122
                                        waterDepth++;                                        // yh.java:123
                                    } while (waterY > 0 && belowId != 0
                                            && MiteMapColors.isLiquidId(belowId));            // yh.java:124
                                }
                            }

                            averageHeight += (double) columnY / areaBlockCount;               // yh.java:128
                            histogram[blockId]++;                                            // yh.java:129
                        }
                    }
                }

                waterDepth /= areaBlockCount;                                                // yh.java:134
                final int bestBlockId = MiteMapHistogram.winner(histogram, canonicalIds,
                        canonicalCounts, representatives);                                  // yh.java:135-143

                double diff = (averageHeight - previousAverageHeight) * 4.0
                        / (areaSize + 4) + ((imgX + imgZ & 1) - 0.5) * 0.4;                   // yh.java:145
                byte brightness = 1;                                                         // yh.java:146
                if (diff > 0.6) {                                                            // yh.java:147
                    brightness = 2;
                }
                if (diff < -0.6) {                                                           // yh.java:151
                    brightness = 0;
                }

                int colourIndex = 0;                                                         // yh.java:155
                if (bestBlockId > 0) {                                                       // yh.java:156
                    final int materialColour = MiteMapColors.indexOfId(bestBlockId);          // yh.java:157
                    if (MiteMapColors.isWater(materialColour)) {                             // yh.java:158
                        diff = waterDepth * 0.1 + (imgX + imgZ & 1) * 0.2;                   // yh.java:159
                        brightness = 1;                                                      // yh.java:160
                        if (diff < 0.5) {                                                    // yh.java:161
                            brightness = 2;
                        }
                        if (diff > 0.9) {                                                    // yh.java:165
                            brightness = 0;
                        }
                    }
                    colourIndex = materialColour;                                            // yh.java:170
                }

                previousAverageHeight = averageHeight;                                       // yh.java:173
                if (imgZ >= 0 && dx * dx + dz * dz < radius * radius                         // yh.java:174
                        && (!ditherBlack || (imgX + imgZ & 1) != 0)) {
                    // R196 yh.java:157 对 akc.map_color == null 的材质直接解引用并抛出 NPE；
                    // 不把缺失 canonical 颜色静默近似成旧像素。
                    if (!MiteMapColors.hasColour(colourIndex)) {
                        throw new NullPointerException("R196 map_color is null for block id " + bestBlockId);
                    }
                    final byte packed = MiteMapPalette.pack(colourIndex, brightness);     // yh.java:176
                    final int pixelIndex = imgX + imgZ * width;                           // yh.java:177
                    if (data.colors[pixelIndex] != packed) {                              // yh.java:178
                        if (minDirtyRow > imgZ) {                                          // yh.java:179
                            minDirtyRow = imgZ;                                            // yh.java:180
                        }
                        if (maxDirtyRow < imgZ) {                                          // yh.java:181
                            maxDirtyRow = imgZ;                                            // yh.java:182
                        }
                        data.colors[pixelIndex] = packed;                                 // yh.java:183
                    }
                }
            }

            // yh.java:193-195 + ali.java:146-159：整列写完后标脏这一列（-1 表示已发）。
            if (minDirtyRow <= maxDirtyRow) {
                ((MiteMapPacketSync) data).mite$markColumnDirty(player, imgX, minDirtyRow,
                        maxDirtyRow);
            }
        }
    }

    /**
     * R196 高度图取值 {@code chunk.b(x,z)}（{@code adr.java:415}），
     * 其来源 {@code adr.java:437-448} {@code calcHeightMapValue}：
     * 自顶向下找第一个 {@code block_id > 0 && aqz.u[block_id] > 0} 的方块，返回 {@code y + 1}；否则 0。
     *
     * <p>{@code aqz.u} 是方块**光照不透明度**（{@code aqz.java:704} {@code u[cF] = par1}，{@code k(int)}），
     * 端口按既有映射取 {@link MiteBlockProperties#lightOpacity(BlockState)}
     * （两者只在 {@code >0} 与 {@code ==0} 上被使用，见 {@code yh.java:103}）。
     * 现代 {@code Heightmap.Types.WORLD_SURFACE} 仅作"最高非空气方块 + 1"的扫描上界加速，
     * 其上全部是空气（{@code u == 0}），因此结果与逐格全扫等价。
     */
    static int r196Height(final LevelChunk chunk, final int x, final int z,
            final BlockPos.MutableBlockPos pos) {
        int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        for (; y >= chunk.getMinY(); y--) {
            final BlockState state = chunk.getBlockState(pos.set(x, y, z));
            if (!state.isAir() && MiteBlockProperties.lightOpacity(state) > 0) {
                return y + 1;
            }
        }
        return 0;
    }

    /** {@code adr.a(x,y,z)}：区块内方块 id（空气 = 0，与 {@code aqz.s[0]} 对应）。 */
    private static int blockIdAt(final LevelChunk chunk, final int x, final int y, final int z,
            final BlockPos.MutableBlockPos pos) {
        return BuiltInRegistries.BLOCK.getId(chunk.getBlockState(pos.set(x, y, z)).getBlock());
    }
}
