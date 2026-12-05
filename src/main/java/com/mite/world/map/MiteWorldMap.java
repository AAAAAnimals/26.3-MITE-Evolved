package com.mite.world.map;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * R196 服务端世界地图栅格（{@code WorldMap.java} 全文移植，599 行）。
 *
 * <p>每格 4 字节：{@code block_id}（1B）、{@code light | depth << 4}（1B）、{@code height_on_map}（1B）、
 * {@code biome_id | 128(已测) | 64(由地图物品测过)}（1B）。栅格边长 {@code size}
 * （{@code default_world_map_size}，默认 4096 ⇒ 67MB direct buffer），中心为世界坐标 0，
 * 即索引 {@code x + size/2 + (z + size/2) * size}。
 *
 * <p>只会在**主世界**创建（{@code js.java:169-171} 要求 {@code this.t.i == 0}），
 * 文件名 {@code <世界名,-替空格,小写>-<overworld|nether|underworld|unknown-dimension>.map}，
 * 落在进程工作目录（R196 {@code new File(getFilename(world))} 即相对路径）。
 */
public final class MiteWorldMap {
    public int size;
    public int size_divided_by_2;
    public int size_squared;
    public static final int bytes_per_pixel = 4;
    public int bytes_in_map;
    private ByteBuffer data;
    private byte[] copy_of_data;
    private String progressive_filename;
    private RandomAccessFile progressive_file;
    private static final int ticks_between_progressive_writes = 1200;
    private int progressive_write_counter = -ticks_between_progressive_writes;
    private int bytes_written_to_temporary_file;
    private static final int bytes_to_write_to_temporary_file_per_tick = 1024;

    private final ServerLevel world;

    /** {@code WorldMap.java:29-43}：读档失败（含文件不存在）则按配置尺寸新建并清生物群系字节。 */
    public MiteWorldMap(final ServerLevel world) {
        this.world = world;
        try {
            this.readFromFile();
        } catch (final IOException e) {
            this.size = MiteMappingConfig.defaultWorldMapSize();
            this.size_divided_by_2 = this.size / 2;
            this.size_squared = this.size * this.size;
            this.bytes_in_map = this.size_squared * 4;
            this.data = ByteBuffer.allocateDirect(this.bytes_in_map);
            this.clearBiomeData();
        }
    }

    /** {@code WorldMap.java:45-58}。R196 按维度字节 id 命名（-2 underworld / -1 nether / 0 overworld）。 */
    private static String getFilename(final ServerLevel world) {
        final String dimensionName;
        final ResourceKey<Level> dimension = world.dimension();
        if (Level.OVERWORLD.equals(dimension)) {
            dimensionName = "overworld";
        } else if (Level.NETHER.equals(dimension)) {
            dimensionName = "nether";
        } else if (Level.END.equals(dimension)) {
            // R196 的第三个维度（id -2）是 underworld，对应端口的 End 槽位。
            dimensionName = "underworld";
        } else {
            dimensionName = "unknown-dimension";
        }
        final String levelName = world.getServer().getWorldData().getLevelName()
                .replaceAll(" ", "-").toLowerCase();
        return levelName + "-" + dimensionName + ".map";
    }

    /** {@code WorldMap.java:60-64}：每 4 字节的第 3 字节（生物群系）置 63。 */
    private void clearBiomeData() {
        for (int i = 3; i < this.bytes_in_map; i += 4) {
            this.data.put(i, (byte) 63);
        }
    }

    /** {@code WorldMap.java:66-71}：清"已测"标志的低位（{@code & 127}）。 */
    public void markPixelDirty(final int x, final int z) {
        if (this.isXZOnMap(x, z)) {
            final int data_offset = this.getDataOffsetForPixel(x, z) + 3;
            this.data.put(data_offset, (byte) (this.data.get(data_offset) & 127));
        }
    }

    /** {@code WorldMap.java:73-75}。 */
    private int getPixelIndex(final int x, final int z) {
        return x + this.size_divided_by_2 + (z + this.size_divided_by_2) * this.size;
    }

    /** {@code WorldMap.java:77-79}。 */
    private int getDataOffsetForPixel(final int x, final int z) {
        return (x + this.size_divided_by_2 + (z + this.size_divided_by_2) * this.size) * 4;
    }

    private int getMinMapXZ() {
        return -this.size_divided_by_2;
    }

    private int getMaxMapXZ() {
        return this.size_divided_by_2 - 1;
    }

    private boolean isXZOnMap(final int x_or_z) {
        return x_or_z >= -this.size_divided_by_2 && x_or_z < this.size_divided_by_2;
    }

    private boolean isXZOnMap(final int x, final int z) {
        return x >= -this.size_divided_by_2 && x < this.size_divided_by_2
                && z >= -this.size_divided_by_2 && z < this.size_divided_by_2;
    }

    /** {@code WorldMap.java:97-114}：边长由文件长度反推（{@code sqrt(bytes/4)}）。 */
    private void readFromFile() throws IOException {
        final FileInputStream fis = new FileInputStream(new File(getFilename(this.world)));
        final FileChannel channel = fis.getChannel();
        this.bytes_in_map = (int) channel.size();
        this.size_squared = this.bytes_in_map / 4;
        this.size = (int) Math.sqrt((double) this.size_squared);
        this.size_divided_by_2 = this.size / 2;
        if (this.data != null && this.bytes_in_map <= this.data.capacity()) {
            ((Buffer) this.data).clear();
        } else {
            this.data = ByteBuffer.allocateDirect(this.bytes_in_map);
        }
        channel.read(this.data);
        ((Buffer) this.data).flip();
        fis.close();
        this.log("Map loaded, size is " + this.size + "x" + this.size
                + " (" + this.bytes_in_map / 1024 / 1024 + "MB of memory)");
    }

    /** {@code WorldMap.java:116-145}：调试用 {@code map_colors.txt}。 */
    private void writeMapColorsToFile() {
        try (FileWriter fw = new FileWriter("map_colors.txt")) {
            final StringBuilder sb = new StringBuilder();
            final int limit = Math.min(256, BuiltInRegistries.BLOCK.size());
            for (int i = 0; i < 256; i++) {
                if (i > 0) {
                    sb.append('\n');
                }
                final int index = i < limit ? MiteMapColors.indexOfId(i) : MiteMapColors.NO_COLOUR;
                if (index != MiteMapColors.NO_COLOUR) {
                    final int rgb = MiteMapPalette.rgb(index);
                    sb.append(i).append(',').append(rgb >> 16 & 0xFF).append(',')
                            .append(rgb >> 8 & 0xFF).append(',').append(rgb & 0xFF);
                } else {
                    sb.append(i).append(",0,0,0");
                }
            }
            fw.write(sb.toString());
        } catch (final Exception e) {
            // R196 同样吞掉异常（WorldMap.java:143-144）。
        }
    }

    /** {@code WorldMap.java:147-174}：把 day(4B) + tickOfDay(2B) 藏进前 6 个"空气/沙"像素的第 1 字节。 */
    private void updateEmbeddedData() {
        int length_of_data_to_embed = 0;
        final byte[] data_to_embed = new byte[64];
        final int day_of_world = MiteMappingConfig.dayOfWorld(this.world);
        final int tick_of_day = MiteMappingConfig.adjustedTimeOfDay(this.world);
        data_to_embed[length_of_data_to_embed++] = (byte) (day_of_world & 0xFF);
        data_to_embed[length_of_data_to_embed++] = (byte) (day_of_world >> 8 & 0xFF);
        data_to_embed[length_of_data_to_embed++] = (byte) (day_of_world >> 16 & 0xFF);
        data_to_embed[length_of_data_to_embed++] = (byte) (day_of_world >> 24 & 0xFF);
        data_to_embed[length_of_data_to_embed++] = (byte) (tick_of_day & 0xFF);
        data_to_embed[length_of_data_to_embed++] = (byte) (tick_of_day >> 8 & 0xFF);
        int index_of_next_byte_to_embed = -1;
        final int sand_id = BuiltInRegistries.BLOCK.getId(Blocks.SAND);   // aqz.J (id 12)

        int block_id;
        for (int offset_of_last_hosting_pixel = -4;
                ++index_of_next_byte_to_embed != length_of_data_to_embed;
                this.data.put(offset_of_last_hosting_pixel + 1,
                        data_to_embed[index_of_next_byte_to_embed])) {
            do {
                offset_of_last_hosting_pixel += 4;
                if (offset_of_last_hosting_pixel >= this.bytes_in_map) {
                    return;
                }
                block_id = this.data.get(offset_of_last_hosting_pixel);
            } while (block_id != 0 && block_id != sand_id);
        }
    }

    /** {@code WorldMap.java:176-201}：先试渐进写；失败才整块写 {@code .tmp} 再 rename。 */
    public void writeToFile() {
        if (!this.writeToFileProgressively(true)) {
            try {
                this.updateEmbeddedData();
                final File temporary = new File(getFilename(this.world) + ".tmp");
                final FileOutputStream fos = new FileOutputStream(temporary);
                final FileChannel fc = fos.getChannel();
                ((Buffer) this.data).rewind();
                fc.write(this.data);
                fos.flush();
                fos.close();
                final File file = new File(getFilename(this.world));
                if (file.exists() && !file.delete()) {
                    this.logError("writeToFile: Wasn't able to delete " + file.getName());
                }
                if (!temporary.renameTo(file)) {
                    this.logError("writeToFile: Wasn't able to rename " + temporary.getName()
                            + " to " + file.getName());
                }
            } catch (final IOException e) {
                this.logError("writeToFile: Exception occured while trying to write world map to file");
            }
            this.writeMapColorsToFile();
        }
    }

    /** {@code WorldMap.java:203-215}。 */
    private void resetProgressiveFile() {
        this.progressive_filename = null;
        if (this.progressive_file != null) {
            try {
                this.progressive_file.close();
            } catch (final IOException e) {
                // ignore
            }
            this.progressive_file = null;
        }
        this.progressive_write_counter = -ticks_between_progressive_writes;
    }

    /**
     * {@code WorldMap.java:217-288}：计数器驱动四阶段（0 备拷贝 / 1 快照+开 .unfinished /
     * 2 每 tick 1024B 写 / 2 收尾 rename）。flush=true 时一次到底。
     */
    public boolean writeToFileProgressively(final boolean flush) {
        this.progressive_write_counter++;
        if (this.progressive_write_counter == 0) {
            if (this.copy_of_data == null || this.copy_of_data.length != this.data.capacity()) {
                this.copy_of_data = new byte[this.data.capacity()];
            }
        } else if (this.progressive_write_counter == 1) {
            this.updateEmbeddedData();
            ((Buffer) this.data).rewind();
            this.data.get(this.copy_of_data);
            if (this.progressive_file != null) {
                try {
                    this.progressive_file.close();
                } catch (final IOException e) {
                    // ignore
                }
            }
            try {
                this.progressive_filename = getFilename(this.world) + ".unfinished";
                this.progressive_file = new RandomAccessFile(this.progressive_filename, "rw");
                this.progressive_file.setLength(0L);
                this.bytes_written_to_temporary_file = 0;
            } catch (final IOException e) {
                this.logError("writeToFileProgressively: Exception occured while trying to write world map"
                        + " to file (Stage 1)");
                this.resetProgressiveFile();
            }
        } else if (this.progressive_write_counter == 2
                && this.bytes_written_to_temporary_file < this.bytes_in_map) {
            this.progressive_write_counter--;
            try {
                final int bytes_to_write = flush
                        ? this.bytes_in_map - this.bytes_written_to_temporary_file
                        : Math.min(bytes_to_write_to_temporary_file_per_tick,
                                this.bytes_in_map - this.bytes_written_to_temporary_file);
                this.progressive_file.write(this.copy_of_data, this.bytes_written_to_temporary_file,
                        bytes_to_write);
                this.bytes_written_to_temporary_file += bytes_to_write;
            } catch (final IOException e) {
                this.resetProgressiveFile();
            }
            if (flush) {
                this.writeToFileProgressively(false);
            }
        } else if (this.progressive_write_counter == 2) {
            try {
                this.progressive_file.close();
                final File src = new File(this.progressive_filename);
                final File dest = new File(getFilename(this.world));
                if (dest.exists() && !dest.delete()) {
                    this.logError("writeToFileProgressively: Wasn't able to delete " + dest.getName());
                    this.resetProgressiveFile();
                    return false;
                }
                if (!src.renameTo(dest)) {
                    this.logError("writeToFileProgressively: Wasn't able to rename " + src.getName()
                            + " to " + dest.getName());
                    this.resetProgressiveFile();
                    return false;
                }
                this.writeMapColorsToFile();
            } catch (final IOException e) {
                this.logError("writeToFileProgressively: Exception occured while trying to write world map"
                        + " to file (Stage 3)");
                this.resetProgressiveFile();
                return false;
            }
            this.resetProgressiveFile();
            return true;
        }
        return false;
    }

    /**
     * {@code WorldMap.java:290-379}：双环采样，每格取"地表（高度图-1）向上第一个非空气且地图色不透明的方块"，
     * 液体记深度、光写第 1 字节、生物群系首次写入、128/64 两个状态位；单次最多 1024 格。
     */
    public int addSurvey(final ServerLevel world, final int center_x, final int center_z,
            final int radius, final boolean done_by_map) {
        final int minus_radius = -radius;
        final int radius_sq = radius * radius;
        final int radius_minus_2 = radius - 2;
        final int radius_minus_2_sq = radius_minus_2 * radius_minus_2;
        final int min_XZ = this.getMinMapXZ();
        final int max_XZ = this.getMaxMapXZ();
        int blocks_surveyed = 0;
        final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int dx = minus_radius; dx <= radius; dx++) {
            final int x = center_x + dx;
            if (x < min_XZ) {
                continue;
            }
            if (x > max_XZ) {
                break;
            }
            for (int dz = minus_radius; dz <= radius; dz++) {
                final int z = center_z + dz;
                if (z < min_XZ) {
                    continue;
                }
                if (z > max_XZ) {
                    break;
                }
                final int distance_sq = dx * dx + dz * dz;
                if (!done_by_map
                        && (distance_sq >= radius_sq
                                || (distance_sq >= radius_minus_2_sq && (x + z) % 2 == 0))) {
                    continue;
                }
                final int data_offset = this.getDataOffsetForPixel(x, z);
                byte biome_byte = this.data.get(data_offset + 3);
                final boolean has_been_surveyed_by_map = (biome_byte & 64) != 0;
                if ((biome_byte & 128) != 0 && !(done_by_map && !has_been_surveyed_by_map)) {
                    continue;
                }
                final LevelChunk chunk = world.getChunk(SectionPos.blockToSectionCoord(x),
                        SectionPos.blockToSectionCoord(z));
                if (chunk.isEmpty()) {
                    continue;
                }
                final int x_in_chunk = x & 15;
                final int z_in_chunk = z & 15;
                int y = MiteMapRenderer.r196Height(chunk, x_in_chunk, z_in_chunk, pos) + 1 - 2;
                int height_on_map = y;
                int block_id = blockIdAt(chunk, x_in_chunk, y, z_in_chunk, pos);

                int block_id_above;
                while ((block_id_above = blockIdAt(chunk, x_in_chunk, y + 1, z_in_chunk, pos)) != 0) {
                    y++;
                    if (!MiteMapColors.isTransparent(MiteMapColors.indexOfId(block_id_above))) {
                        height_on_map = y;
                        block_id = block_id_above;
                    }
                }

                int depth;
                if (MiteMapColors.isLiquidId(block_id)) {
                    depth = 1;
                    for (int y_below = y; --y_below >= 0;) {
                        final int block_id_below = blockIdAt(chunk, x_in_chunk, y_below, z_in_chunk, pos);
                        if (block_id_below == 0 || !MiteMapColors.isLiquidId(block_id_below)) {
                            break;
                        }
                        depth++;
                    }
                } else {
                    depth = 0;
                }

                this.data.put(data_offset, (byte) block_id);
                this.data.put(data_offset + 1, (byte) (world.getBrightness(LightLayer.BLOCK,
                        pos.set(x, y, z)) | depth << 4));
                this.data.put(data_offset + 2, (byte) height_on_map);
                if ((biome_byte & 63) == 63) {
                    biome_byte = (byte) biomeId(world, pos.set(x, y, z));
                }
                biome_byte = (byte) (biome_byte | 128);
                if (has_been_surveyed_by_map || done_by_map) {
                    biome_byte = (byte) (biome_byte | 64);
                }
                this.data.put(data_offset + 3, biome_byte);
                if (++blocks_surveyed >= 1024) {
                    return blocks_surveyed;
                }
            }
        }
        return blocks_surveyed;
    }

    /** {@code WorldMap.java:577-590}。 */
    public String getPixelInfo(final int x, final int z) {
        if (!this.isXZOnMap(x, z)) {
            return "Off-map";
        }
        final int offset = this.getDataOffsetForPixel(x, z);
        final int block_id = this.data.get(offset);
        final int complex_byte = this.data.get(offset + 1);
        final int metadata = complex_byte & 15;
        final int depth = complex_byte >> 4 & 15;
        final int height = this.data.get(offset + 2);
        final int biome_id = this.data.get(offset + 3);
        return "block_id=" + block_id + " metadata=" + metadata + " depth=" + depth
                + " height=" + height + " biome_id=" + biome_id;
    }

    /** {@code WorldMap.java:592-598}：世界创建时删掉上一个同名世界的地图文件。 */
    public static void deleteMapFile(final ServerLevel world) {
        final String filename = getFilename(world);
        final File file = new File(filename);
        if (file.exists() && !file.delete()) {
            org.slf4j.LoggerFactory.getLogger(MiteWorldMap.class)
                    .warn("Unable to delete previous world map file {}", filename);
        }
    }

    private static int blockIdAt(final LevelChunk chunk, final int x, final int y, final int z,
            final BlockPos.MutableBlockPos pos) {
        final BlockState state = chunk.getBlockState(pos.set(x, y, z));
        return state.isAir() ? 0 : BuiltInRegistries.BLOCK.getId(state.getBlock());
    }

    private static int biomeId(final ServerLevel world, final BlockPos pos) {
        return world.registryAccess().lookupOrThrow(Registries.BIOME)
                .getId(world.getBiome(pos).value());
    }

    private void log(final String message) {
        org.slf4j.LoggerFactory.getLogger(MiteWorldMap.class).info(message);
    }

    private void logError(final String message) {
        org.slf4j.LoggerFactory.getLogger(MiteWorldMap.class).error(message);
    }
}
