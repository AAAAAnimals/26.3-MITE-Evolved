package com.mite.content;

import java.util.Arrays;
import java.util.Random;

/**
 * S1-066 洞穴网络细胞生成器（canonical {@code CaveNetworkGenerator}，忠实移植）。
 *
 * <p>{@code use_optimized_code=true}（canonical 默认且从未改变）→ excavate/smoothen 走 **optimized** 路径。
 * 索引 {@code getIndex(x,y,z)=x+(z<<6)+(y<<12)}（size_x=size_z=64）→ {@code x + z*size_x + y*size_xz}。
 * apply 使用**纯数组** {@code (local_x*16+local_z)*128 + y}，不触碰世界对象。
 */
public final class MiteCaveNetworkGenerator {
	private static final int CELL_WALL = 1;

	// canonical 方块 id
	private static final int STONE = 1;
	private static final int SAND = 12;
	private static final int SANDSTONE = 24;
	private static final int CLAY = 82;        // aqz.bb
	private static final int WATER_STILL = 9;  // aqz.G
	private static final int MYCELIUM = 110;   // aqz.bD

	private final MiteCaveNetworkStub stub;
	private final int sizeX;
	private final int sizeZ;
	private final int sizeY;
	private final int volume;
	private final byte[] cells;
	private final byte[] cellsCopy;
	private final byte[] wallMask;
	/** smoothenOptimized 的滑动求和缓冲（只在平滑时用，复用避免每次分配）。 */
	private byte[] sumY;
	private byte[] sumYZ;
	private final Random rand;
	private final int sizeXZ;
	private final boolean hasMycelium;
	private boolean hasRaisedShellFloor;

	public MiteCaveNetworkGenerator(MiteCaveNetworkStub stub) {
		this.stub = stub;
		this.sizeX = stub.getSizeX();
		this.sizeY = stub.getSizeY();
		this.sizeZ = stub.getSizeZ();
		this.volume = this.sizeX * this.sizeY * this.sizeZ;
		this.cells = new byte[this.volume];
		this.cellsCopy = new byte[this.cells.length];
		this.wallMask = new byte[this.cells.length];

		if (stub.hasLegacySeed()) {
			this.rand = new Random(stub.getLegacySeed());
			this.rand.nextInt(200);
			this.rand.nextInt(2);
			this.rand.nextLong();
		} else {
			this.rand = new Random(stub.getSeed());
			this.rand.nextInt();
		}

		this.sizeXZ = this.sizeX * this.sizeZ;
		this.hasMycelium = stub.hasMycelium();
		this.generate();
	}

	public int getOriginChunkX() {
		return this.stub.getOriginChunkX();
	}

	public int getOriginChunkZ() {
		return this.stub.getOriginChunkZ();
	}

	private void fill(int value) {
		Arrays.fill(this.cells, (byte) value);
	}

	private void fill(int value, float percentage) {
		for (int i = 0; i < this.cells.length; i++) {
			if (this.rand.nextFloat() < percentage) {
				this.cells[i] = (byte) value;
			}
		}
	}

	private void fillRandomSubVolumeWithBias(float bias, float minVolumeFraction, float maxVolumeFraction) {
		int subSizeX;
		int subSizeY;
		int subSizeZ;
		float volumeFraction;

		do {
			subSizeX = this.rand.nextInt(this.sizeX) + 1;
			subSizeY = this.rand.nextInt(this.sizeY) + 1;
			subSizeZ = this.rand.nextInt(this.sizeZ) + 1;
			volumeFraction = (float) (subSizeX * subSizeY * subSizeZ) / this.volume;
		} while (volumeFraction < minVolumeFraction || volumeFraction > maxVolumeFraction);

		int x = this.rand.nextBoolean() ? 0 : this.sizeX - subSizeX;
		int y = this.rand.nextBoolean() ? 0 : this.sizeY - subSizeY;
		int z = this.rand.nextBoolean() ? 0 : this.sizeZ - subSizeZ;

		for (int dx = 0; dx < subSizeX; dx++) {
			for (int dz = 0; dz < subSizeZ; dz++) {
				for (int dy = 0; dy < subSizeY; dy++) {
					this.setValueAt(x + dx, y + dy, z + dz, this.rand.nextFloat() < bias ? 0 : 1);
				}
			}
		}
	}

	private void fillBottomHalfWithAirBias() {
		float bias = 0.51F + this.rand.nextFloat() * 0.01F;

		for (int dx = 0; dx < this.sizeX; dx++) {
			for (int dz = 0; dz < this.sizeZ; dz++) {
				for (int dy = 0; dy < this.sizeY / 2; dy++) {
					this.setValueAt(dx, dy, dz, this.rand.nextFloat() < bias ? 0 : 1);
				}
			}
		}
	}

	private void raiseFloor() {
		int amount = this.rand.nextInt(this.sizeY / 2 + 1);

		for (int x = 0; x < this.sizeX; x++) {
			for (int z = 0; z < this.sizeZ; z++) {
				for (int y = 0; y < amount; y++) {
					this.setValueAt(x, y, z, this.rand.nextFloat() < 0.47F ? 0 : 1);
				}
			}
		}
	}

	private void lowerCeiling() {
		int amount = this.rand.nextInt(this.sizeY / 2 + 1);

		for (int x = 0; x < this.sizeX; x++) {
			for (int z = 0; z < this.sizeZ; z++) {
				for (int y = this.sizeY - amount; y < this.sizeY; y++) {
					this.setValueAt(x, y, z, this.rand.nextFloat() < 0.47F ? 0 : 1);
				}
			}
		}
	}

	public void generateInterior(int smoothening) {
		this.fill(1);
		this.fill(0, 0.5F);

		if (!this.stub.hasLegacySeed() && this.rand.nextBoolean()) {
			this.fillRandomSubVolumeWithBias(0.51F, 0.0F, 0.5F);
		}

		if (!this.stub.hasLegacySeed() && this.rand.nextBoolean()) {
			this.fillRandomSubVolumeWithBias(0.49F, 0.0F, 0.5F);
		}

		if (this.hasMycelium) {
			if (!this.stub.hasLegacySeed() && this.rand.nextBoolean()) {
				this.lowerCeiling();
			}

			this.fillBottomHalfWithAirBias();
		} else {
			if (this.rand.nextBoolean()) {
				this.fillRandomSubVolumeWithBias(0.48F, 0.0F, 0.5F);
			}

			if (this.rand.nextFloat() < 0.8F) {
				if (this.rand.nextBoolean()) {
					this.raiseFloor();
				} else {
					this.lowerCeiling();
				}
			} else if (this.rand.nextBoolean()) {
				this.fillBottomHalfWithAirBias();
			}
		}

		this.smoothen(smoothening);
	}

	private void excavate(int iterations) {
		this.excavateOptimized(iterations);
	}

	private void excavateOptimized(int iterations) {
		for (int i = 0; i < iterations; i++) {
			System.arraycopy(this.cells, 0, this.cellsCopy, 0, this.cells.length);

			for (int x = 1; x < this.sizeX - 1; x++) {
				for (int z = 1; z < this.sizeZ - 1; z++) {
					for (int y = 1; y < this.sizeY - 1; y++) {
						int index = x + z * this.sizeX + y * this.sizeXZ;

						if (this.cellsCopy[index] == 0) {
							int ran = this.rand.nextInt(6);

							if (ran == 0) {
								this.cells[index - this.sizeXZ] = 0;
							} else if (ran == 1) {
								this.cells[index + this.sizeXZ] = 0;
							} else if (ran == 2) {
								this.cells[index - 1] = 0;
							} else if (ran == 3) {
								this.cells[index + 1] = 0;
							} else if (ran == 4) {
								this.cells[index - this.sizeX] = 0;
							} else {
								this.cells[index + this.sizeX] = 0;
							}
						}
					}
				}
			}
		}
	}

	public void generateShell(int smoothening) {
		this.fill(1);
		float centerX = this.sizeX * 0.5F;
		float centerZ = this.sizeZ * 0.5F;
		this.hasRaisedShellFloor = this.hasMycelium || this.rand.nextBoolean();

		for (int x = 16; x < this.sizeX - 16; x++) {
			for (int z = 16; z < this.sizeZ - 16; z++) {
				for (int y = this.hasRaisedShellFloor ? 24 : 16; y < this.sizeY - 16; y++) {
					float dx = x + 0.5F - centerX;
					float dz = z + 0.5F - centerZ;

					if (!(dx * dx + dz * dz > 256.0F)) {
						this.setValueAt(x, y, z, 0);
					}
				}
			}
		}

		this.excavate(Math.max(this.sizeX / 2, Math.max(this.sizeZ / 2, this.sizeY / 2)));
		this.smoothen(smoothening);
		System.arraycopy(this.cells, 0, this.wallMask, 0, this.cells.length);
	}

	public int getIndex(int x, int y, int z) {
		return x + (z << 6) + (y << 12);
	}

	public void setValueAt(int x, int y, int z, int value) {
		this.cells[this.getIndex(x, y, z)] = (byte) value;
	}

	public byte getValueAt(int x, int y, int z) {
		return this.cells[this.getIndex(x, y, z)];
	}

	public void smoothen() {
		this.smoothenOptimized();
	}

	/**
	 * 与 R196 {@code CaveNetworkGenerator.smoothenOptimized} 结果逐位相同：内部格子 = 3×3×3 邻域非零个数 ≥14 时保留
	 * （原值 0 记为 1），否则置 0；边界格不变。性能：原实现每格最多读 27 个邻居，这里改为 y→z→x 三次滑动求和
	 * （整数计数，可分离，结果完全一致）。
	 */
	private void smoothenOptimized() {
		System.arraycopy(this.cells, 0, this.cellsCopy, 0, this.cells.length);
		final int sx = this.sizeX;
		final int sxz = this.sizeXZ;
		final byte[] copy = this.cellsCopy;
		final int n = copy.length;
		if (this.sumY == null) {
			this.sumY = new byte[n];
			this.sumYZ = new byte[n];
		}

		final byte[] sumY = this.sumY;
		final byte[] sumYZ = this.sumYZ;

		for (int y = 1; y < this.sizeY - 1; y++) {
			int base = y * sxz;

			for (int i = base; i < base + sxz; i++) {
				sumY[i] = (byte) ((copy[i - sxz] != 0 ? 1 : 0) + (copy[i] != 0 ? 1 : 0) + (copy[i + sxz] != 0 ? 1 : 0));
			}

			for (int z = 1; z < this.sizeZ - 1; z++) {
				int row = base + z * sx;

				for (int i = row; i < row + sx; i++) {
					sumYZ[i] = (byte) (sumY[i - sx] + sumY[i] + sumY[i + sx]);
				}
			}
		}

		for (int y = 1; y < this.sizeY - 1; y++) {
			for (int z = 1; z < this.sizeZ - 1; z++) {
				int row = y * sxz + z * sx;

				for (int x = 1; x < sx - 1; x++) {
					int index = row + x;
					int numWalls = sumYZ[index - 1] + sumYZ[index] + sumYZ[index + 1];
					byte wallValue = copy[index];

					if (wallValue == 0) {
						wallValue = 1;
					}

					this.cells[index] = numWalls < 14 ? 0 : wallValue;
				}
			}
		}
	}

	/** R196 原始逐邻居实现，仅供等价性自检。 */
	void smoothenReference() {
		System.arraycopy(this.cells, 0, this.cellsCopy, 0, this.cells.length);
		int[] indexDeltas = new int[27];
		int indexDeltasIndex = -1;

		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				for (int dy = -1; dy <= 1; dy++) {
					indexDeltas[++indexDeltasIndex] = dx + dz * this.sizeX + dy * this.sizeXZ;
				}
			}
		}

		for (int y = 1; y < this.sizeY - 1; y++) {
			int index = y * this.sizeXZ;

			for (int z = 1; z < this.sizeZ - 1; z++) {
				index += this.sizeX;

				for (int x = 1; x < this.sizeX - 1; x++) {
					byte wallValue = this.cellsCopy[++index];

					if (wallValue == 0) {
						wallValue = 1;
					}

					int numWalls = 0;

					for (int i = 0; i < indexDeltas.length; i++) {
						if (this.cellsCopy[index + indexDeltas[i]] != 0) {
							if (++numWalls > 13) {
								break;
							}
						}
					}

					this.cells[index] = numWalls < 14 ? 0 : wallValue;
				}

				index -= this.sizeX - 2;
			}
		}
	}

	public void smoothen(int numIterations) {
		while (--numIterations >= 0) {
			this.smoothen();
		}
	}

	public void applyWallMask(int smoothening) {
		for (int i = 0; i < this.cells.length; i++) {
			if (this.wallMask[i] != 0) {
				this.cells[i] = this.wallMask[i];
			}
		}

		this.smoothen(smoothening);
	}

	private void removePockmarks() {
		for (int x = 0; x < this.sizeX; x++) {
			for (int z = 0; z < this.sizeZ; z++) {
				int index = this.getIndex(x, 0, z);

				if (this.cells[index] == 0 && this.cells[index + this.sizeXZ] != 0) {
					this.cells[index] = 1;
				}

				index = this.getIndex(x, this.sizeY - 1, z);

				if (this.cells[index] == 0 && this.cells[index - this.sizeXZ] != 0) {
					this.cells[index] = 1;
				}
			}
		}

		for (int x = 0; x < this.sizeX; x++) {
			for (int y = 0; y < this.sizeY; y++) {
				int index = this.getIndex(x, y, 0);

				if (this.cells[index] == 0 && this.cells[index + this.sizeX] != 0) {
					this.cells[index] = 1;
				}

				index = this.getIndex(x, y, this.sizeZ - 1);

				if (this.cells[index] == 0 && this.cells[index - this.sizeX] != 0) {
					this.cells[index] = 1;
				}
			}
		}

		for (int z = 0; z < this.sizeZ; z++) {
			for (int y = 0; y < this.sizeY; y++) {
				int index = this.getIndex(0, y, z);

				if (this.cells[index] == 0 && this.cells[index + 1] != 0) {
					this.cells[index] = 1;
				}

				index = this.getIndex(this.sizeX - 1, y, z);

				if (this.cells[index] == 0 && this.cells[index - 1] != 0) {
					this.cells[index] = 1;
				}
			}
		}
	}

	private void generate() {
		int[] smoothening = new int[3];
		int ran = this.rand.nextInt(3);

		if (ran == 0) {
			smoothening[0] = 2;
			smoothening[1] = this.rand.nextInt(57) + 8;
			smoothening[2] = 2 - smoothening[0];
		} else if (ran == 1) {
			smoothening[0] = this.rand.nextInt(3);
			int total = this.rand.nextInt(57) + 8;
			smoothening[1] = this.rand.nextInt(total + 1);
			smoothening[2] = total - smoothening[1];

			if (smoothening[0] + smoothening[2] < 2) {
				smoothening[1] -= 2;
				smoothening[2] += 2;
			}
		} else {
			smoothening[0] = 0;
			smoothening[1] = 0;
			smoothening[2] = this.rand.nextInt(57) + 8;
		}

		this.generateShell(smoothening[0]);
		this.generateInterior(smoothening[1]);
		this.applyWallMask(smoothening[2]);
		this.removePockmarks();
	}

	private static boolean isFallingBlock(int blockId) {
		// canonical BlockFalling 子类实例 id：dirt(anx=3), sand(aos=12), gravel(aoo=13), tnt(are=46),
		// soul_sand(aqn=88), anvil(amv=145/229/230/231/232/233/254)
		switch (blockId) {
			case 3:
			case 12:
			case 13:
			case 46:
			case 88:
			case 145:
			case 229:
			case 230:
			case 231:
			case 232:
			case 233:
			case 254:
				return true;
			default:
				return false;
		}
	}

	private void replaceBlockAboveIfUnstable(int localX, int y, int localZ, byte[] blockIds) {
		int blockAboveId = blockIds[(localX * 16 + localZ) * 128 + y + 1];

		if (blockAboveId > 0 && isFallingBlock(blockAboveId & 0xFF)) {
			if (blockIds[(localX * 16 + localZ) * 128 + y + 2] == WATER_STILL) {
				blockIds[(localX * 16 + localZ) * 128 + y + 1] = (byte) CLAY;
			} else {
				blockIds[(localX * 16 + localZ) * 128 + y + 1] = (byte) (blockAboveId == SAND ? SANDSTONE : STONE);
			}
		}
	}

	/** canonical {@code CaveNetworkGenerator.apply:483-549}（纯数组）。 */
	public void apply(int chunkX, int chunkZ, int originChunkX, int originChunkZ, byte[] blockIds) {
		int shiftX = (chunkX - originChunkX) * 16;
		int shiftZ = (chunkZ - originChunkZ) * 16;

		if (this.hasMycelium) {
			int lowestAirCell = this.sizeY;

			for (int localX = 0; localX < 16; localX++) {
				for (int localZ = 0; localZ < 16; localZ++) {
					for (int cellY = 0; cellY < this.sizeY; cellY++) {
						int value = this.getValueAt(shiftX + localX, cellY, shiftZ + localZ);

						if (value == 0) {
							blockIds[(localX * 16 + localZ) * 128 + cellY + 8] = 0;

							if (cellY < lowestAirCell) {
								lowestAirCell = cellY;
							}
						}
					}
				}
			}

			for (int x = 0; x < this.sizeX; x++) {
				for (int z = 0; z < this.sizeZ; z++) {
					for (int y = 0; y < lowestAirCell; y++) {
						if (this.getValueAt(x, y, z) == 0) {
							lowestAirCell = y;
							break;
						}
					}
				}
			}

			for (int localX = 0; localX < 16; localX++) {
				for (int localZ = 0; localZ < 16; localZ++) {
					for (int cellY = Math.max(lowestAirCell, 1); cellY < Math.min(lowestAirCell + 6, this.sizeY - 1); cellY++) {
						if (this.getValueAt(shiftX + localX, cellY, shiftZ + localZ) == 0
								&& this.getValueAt(shiftX + localX, cellY - 1, shiftZ + localZ) == 1) {
							blockIds[(localX * 16 + localZ) * 128 + cellY + 8] = (byte) (
								blockIds[(localX * 16 + localZ) * 128 + cellY + 8 + 1] == 0 ? MYCELIUM : STONE
							);
							blockIds[(localX * 16 + localZ) * 128 + cellY + 8 - 1] = (byte) STONE;
						}
					}
				}
			}
		} else {
			for (int localX = 0; localX < 16; localX++) {
				for (int localZ = 0; localZ < 16; localZ++) {
					for (int y = 8; y < 8 + this.sizeY; y++) {
						if (this.getValueAt(shiftX + localX, y - 8, shiftZ + localZ) == 0) {
							blockIds[(localX * 16 + localZ) * 128 + y] = 0;
						}
					}
				}
			}
		}

		for (int localX = 0; localX < 16; localX++) {
			for (int localZ = 0; localZ < 16; localZ++) {
				for (int y = 8 + this.sizeY - 1; y >= 8; y--) {
					if (this.getValueAt(shiftX + localX, y - 8, shiftZ + localZ) == 0) {
						this.replaceBlockAboveIfUnstable(localX, y, localZ, blockIds);
						break;
					}
				}
			}
		}
	}

	/**
	 * canonical {@code CaveNetworkGenerator.apply(abw world,int x,int y,int z):433-467}（直接写世界）。
	 *
	 * <p>canonical {@code world.c(x,y,z,id)} = {@code f(x,y,z,id,0,3)}（meta 0、flags 3）；
	 * {@code world.c(x,y,z)} = 该位置 block id == 0（即 {@code a(x,y,z)==0}）。世界路径**不做**
	 * {@code replaceBlockAboveIfUnstable}（那只在 chunk 数组路径 469-549）。
	 */
	public void apply(net.minecraft.server.level.ServerLevel level, int x, int y, int z) {
		if (this.hasMycelium) {
			int lowestAirCell = Integer.MAX_VALUE;

			for (int dx = 0; dx < this.sizeX; dx++) {
				for (int dz = 0; dz < this.sizeZ; dz++) {
					for (int dy = 0; dy < this.sizeY; dy++) {
						int value = this.getValueAt(dx, dy, dz);
						setWorldCell(level, x + dx, y + dy, z + dz, value);

						if (value == 0 && dy < lowestAirCell) {
							lowestAirCell = dy;
						}
					}
				}
			}

			for (int dx = 0; dx < this.sizeX; dx++) {
				for (int dz = 0; dz < this.sizeZ; dz++) {
					for (int dy = Math.max(lowestAirCell, 1); dy < Math.min(lowestAirCell + 6, this.sizeY - 1); dy++) {
						if (this.getValueAt(dx, dy, dz) == 0 && this.getValueAt(dx, dy - 1, dz) == 1) {
							setWorldCell(level, x + dx, y + dy, z + dz,
									isAirAt(level, x + dx, y + dy + 1, z + dz) ? MYCELIUM : STONE);
						}
					}
				}
			}
		} else {
			for (int dx = 0; dx < this.sizeX; dx++) {
				for (int dz = 0; dz < this.sizeZ; dz++) {
					for (int dy = 0; dy < this.sizeY; dy++) {
						setWorldCell(level, x + dx, y + dy, z + dz, this.getValueAt(dx, dy, dz));
					}
				}
			}
		}
	}

	/** canonical {@code abw.c(int,int,int,int)} = {@code f(x,y,z,id,0,3)}（meta 0 → defaultBlockState）。 */
	private static void setWorldCell(net.minecraft.server.level.ServerLevel level, int x, int y, int z, int canonicalId) {
		net.minecraft.world.level.block.Block block;

		if (canonicalId == 0) {
			block = net.minecraft.world.level.block.Blocks.AIR;
		} else if (canonicalId == STONE) {
			block = net.minecraft.world.level.block.Blocks.STONE;
		} else if (canonicalId == SAND) {
			block = net.minecraft.world.level.block.Blocks.SAND;
		} else if (canonicalId == SANDSTONE) {
			block = net.minecraft.world.level.block.Blocks.SANDSTONE;
		} else if (canonicalId == CLAY) {
			block = net.minecraft.world.level.block.Blocks.CLAY;
		} else if (canonicalId == WATER_STILL) {
			block = net.minecraft.world.level.block.Blocks.WATER;
		} else if (canonicalId == MYCELIUM) {
			block = net.minecraft.world.level.block.Blocks.MYCELIUM;
		} else {
			// cells 只可能含 0/1（本类所有 fill/smoothen 写入），外加本方法写入的 MYCELIUM；其他 id 不可达。
			return;
		}

		level.setBlock(new net.minecraft.core.BlockPos(x, y, z), block.defaultBlockState(), 3);
	}

	/** canonical {@code abw.c(int,int,int)} = {@code a(x,y,z)==0}（现代 air 家族等价）。 */
	private static boolean isAirAt(net.minecraft.server.level.ServerLevel level, int x, int y, int z) {
		return level.getBlockState(new net.minecraft.core.BlockPos(x, y, z)).isAir();
	}
}
