package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Random;

/**
 * S1-066 主线01：地下世界地牢（canonical {@code afp}，{@code ChunkProviderUnderworld.a:299-314} 每区块 16 次尝试）。
 *
 * <p>忠实移植结构判定/雕刻/鹅卵石与苔石填充/刷怪笼/宝箱位置与朝向；复刻 {@code afp.a} 的 Random 消费顺序
 * （含 {@code nextInt(4)} 苔石分支、宝箱候选、刷怪笼 {@code nextInt(6)}）。
 * 方块访问抽象为 {@link DungeonBlocks}，便于非游戏差分。
 *
 * <p><b>已实现</b>：结构判定/雕刻/鹅卵石与苔石/宝箱(含朝向)/刷怪笼 + 宝箱内容（{@link MiteUnderworldLoot} 消费 Random 并写 ChestBlockEntity）。
 * <p><b>标记未完成</b>：
 * <ul>
 *   <li>宝箱条目真实物品映射部分缺（唱片/ci/桶等，`MiteUnderworldItems` 记录）；附魔书现代 stored-enchantment 仅映射端口已注册的具名附魔。</li>
 *   <li>刷怪笼生物 {@code Longdead/LongdeadGuardian} 的 {@code nextInt(6)} 已消费并传递，但实体类型未注册（不设生物，不回退默认）。</li>
 *   <li>{@code BlockFalling.fallInstantly} 在现代生成期无语义等价（视为无操作）。</li>
 * </ul>
 */
public final class MiteUnderworldDungeon {
	private MiteUnderworldDungeon() {
	}

	/** R196 afp:92-99 checks the full BlockFalling class family, including its undermining subclasses. */
	private static boolean isR196FallingRoof(BlockState state) {
		return state.is(Blocks.SAND) || state.is(Blocks.GRAVEL) || state.is(MiteBlocks.NETHER_GRAVEL)
				|| MiteUnderminable.isUnderminable(state) || state.is(Blocks.TNT)
				|| state.getBlock() instanceof MiteAnvilBlock || state.is(Blocks.ANVIL)
				|| state.is(Blocks.CHIPPED_ANVIL) || state.is(Blocks.DAMAGED_ANVIL);
	}

	/** 刷怪笼生物（canonical {@code afp.pickMobSpawner}：地下世界 Longdead 分支 / 主世界 danger 分支）。 */
	public enum SpawnerMob {
		LONGDEAD, LONGDEAD_GUARDIAN,
		ZOMBIE, GHOUL, SKELETON, SPIDER, WIGHT, DEMON_SPIDER, HELLHOUND
	}

	/** 方块访问抽象（现代用 {@link #of(WorldGenLevel)}；探针用桩）。 */
	public interface DungeonBlocks {
		boolean isAir(int x, int y, int z);

		/** canonical {@code akc.a()} 材质实体性；非空气不代表实体材料。 */
		boolean isSolid(int x, int y, int z);

		boolean isFalling(int x, int y, int z);

		void setAir(int x, int y, int z);

		void setCobblestone(int x, int y, int z);

		void setMossyCobblestone(int x, int y, int z);

		void setChest(int x, int y, int z, Direction facing);

		void setSpawner(int x, int y, int z);

		/** afp:182-184: only an existing tile entity consumes pickMobSpawner RNG. */
		default boolean hasSpawner(int x, int y, int z) { return true; }

		/** 设置刷怪笼生物（实体未注册时不设，不回退现代默认）。 */
		void setSpawnerMob(int x, int y, int z, SpawnerMob mob);

		/**
		 * canonical {@code afp.pickMobSpawner:195-226}：按世界选择刷怪生物并消费对应 Random。
		 * 默认=**地下世界**分支（{@code nextInt(6)==0 ? Guardian : Longdead}）；主世界重写为 danger 分支。
		 */
		default SpawnerMob pickSpawner(Random rand, int y) {
			return rand.nextInt(6) == 0 ? SpawnerMob.LONGDEAD_GUARDIAN : SpawnerMob.LONGDEAD;
		}

		/** canonical afp:164-169：放箱后消费 {@code yc.bY.b(rand)} + {@code mk.generateChestContents(...,8,null)}。 */
		void fillChest(int x, int y, int z, Random rand);
	}

	/** canonical {@code afp.pickMobSpawner} 名称 → 端口实体 id（原版 Zombie/Skeleton/Spider 用 {@code minecraft:}）。 */
	private static net.minecraft.resources.Identifier spawnerEntityId(SpawnerMob mob) {
		return switch (mob) {
			case LONGDEAD -> net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", "longdead");
			case LONGDEAD_GUARDIAN -> net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", "longdead_guardian");
			case ZOMBIE -> net.minecraft.resources.Identifier.withDefaultNamespace("zombie");
			case SKELETON -> net.minecraft.resources.Identifier.withDefaultNamespace("skeleton");
			case SPIDER -> net.minecraft.resources.Identifier.withDefaultNamespace("spider");
			case GHOUL -> net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", "ghoul");
			case WIGHT -> net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", "wight");
			case DEMON_SPIDER -> net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", "demon_spider");
			case HELLHOUND -> net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", "hellhound");
		};
	}

	/** 现代 {@link WorldGenLevel} 适配。**每次 generation operation 捕获一次共享所有者签名数据**（P1 修正）。 */
	public static DungeonBlocks of(WorldGenLevel level) {
		// canonical als:27-29：维度副本共享 world_info.shared；现代等价 = 保存级共享 = **overworld** 的 storage
		// （level.getLevel().getDataStorage 是维度本地，非共享）；所有维度解析到同一 owned 实例。
		net.minecraft.server.level.ServerLevel sharedLevel = level.getLevel().getServer().overworld();
		MiteSignatureData signatures = sharedLevel.getDataStorage().computeIfAbsent(MiteSignatureData.TYPE);
		if (signatures == null) {
			throw new IllegalStateException("MiteUnderworldDungeon: signature SavedData unavailable from shared (overworld) owner");
		}
		return new DungeonBlocks() {
			@Override
			public boolean isAir(int x, int y, int z) {
				return level.getBlockState(new BlockPos(x, y, z)).isAir();
			}

			@Override
			public boolean isSolid(int x, int y, int z) {
				// afp:87-94/124-126 uses material solidity, including ajz plants/snow.
				BlockState s = level.getBlockState(new BlockPos(x, y, z));
				var key = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock());
				return MiteMaterialContract.classify(key == null ? null : key.toString()).isSolid();
			}

			@Override
			public boolean isFalling(int x, int y, int z) {
				return isR196FallingRoof(level.getBlockState(new BlockPos(x, y, z)));
			}

			@Override
			public void setAir(int x, int y, int z) {
				// afp:123/125 -> abw.i:1182-1183 clears with flags 3.
				level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
			}

			@Override
			public void setCobblestone(int x, int y, int z) {
				level.setBlock(new BlockPos(x, y, z), Blocks.COBBLESTONE.defaultBlockState(), 2);
			}

			@Override
			public void setMossyCobblestone(int x, int y, int z) {
				level.setBlock(new BlockPos(x, y, z), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 2);
			}

			@Override
			public void setChest(int x, int y, int z, Direction facing) {
				level.setBlock(new BlockPos(x, y, z),
						Blocks.CHEST.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing), 2);
			}

			@Override
			public void setSpawner(int x, int y, int z) {
				level.setBlock(new BlockPos(x, y, z), Blocks.SPAWNER.defaultBlockState(), 2);
			}

			@Override
			public boolean hasSpawner(int x, int y, int z) {
				return level.getBlockEntity(new BlockPos(x, y, z)) instanceof SpawnerBlockEntity;
			}

			@Override
			public void setSpawnerMob(int x, int y, int z, SpawnerMob mob) {
				if (!(level.getBlockEntity(new BlockPos(x, y, z)) instanceof SpawnerBlockEntity spawner)) {
					return;
				}
				net.minecraft.resources.Identifier id = spawnerEntityId(mob);
				// 实体未注册则不设（记录未完成），不回退现代默认生物。
				// 必须用 getOptional：DefaultedMappedRegistry.getValue 对缺失键回退默认（ENTITY_TYPE 默认=pig）。
				net.minecraft.world.entity.EntityType<?> type =
						net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
				if (type != null) {
					spawner.setEntityId(type, level.getRandom());
				}
			}

			@Override
			public void fillChest(int x, int y, int z, java.util.Random rand) {
				// canonical afp:164-169：整段「滚书→generateChestContents→最终登记」在同一 owner 操作序内串行（whole-chest gate）。
				synchronized (signatures.lock()) {
					MiteUnderworldLoot.Entry book = MiteUnderworldLoot.rollEnchantedBook(rand);
					if (!(level.getBlockEntity(new BlockPos(x, y, z))
							instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest)) {
						return; // BE 为 null：仅消费书随机
					}
					MiteUnderworldLoot.Entry[] contents = MiteUnderworldLoot.contentsWith(book);
					final net.minecraft.world.level.block.entity.ChestBlockEntity chestRef = chest;
					MiteUnderworldLoot.generateChest(rand, contents, MiteUnderworldLoot.totalWeight(), 27, signatures,
							new MiteUnderworldLoot.ChestSink() {
								private net.minecraft.world.item.ItemStack pending;

								@Override
								public void prepare(MiteUnderworldLoot.Entry entry, int quantity, boolean applyDamage) {
									net.minecraft.world.item.Item item = MiteUnderworldItems.resolve(entry.key());
									if (item == null) {
										this.pending = null; // 未注册物品：已消费 Random，内容记录未完成（不回退默认）
										return;
									}
									net.minecraft.world.item.ItemStack stack =
											new net.minecraft.world.item.ItemStack(item, quantity);
									if (entry.book() != null) {
										MiteUnderworldItems.applyBookEnchantment(
												level.registryAccess()
														.lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT),
												stack, entry.book());
									}
									if (applyDamage) {
										// canonical mk:125-126：损伤在槽位 nextInt 之前（本 prepare 先于 write）。
										MiteUnderworldItems.applyRandomItemStackDamageForChest(stack);
									}
									this.pending = stack;
								}

								@Override
								public void write(int slot) {
									if (this.pending != null) {
										chestRef.setItem(slot, this.pending);
									}
								}
							});
				}
			}
		};
	}

	/**
	 * 主世界 {@link WorldGenLevel} 适配（canonical {@code afp} 主世界分支）：宝箱走 {@link MiteDungeonLoot}（overworld 表），
	 * 刷怪走 {@code pickMobSpawner} 的 danger 分支。**接线已落地**（2026-10-16 F1-027 更正旧注释）：
	 * `MiteOverworldChunkGenerator.applyBiomeDecoration:204-211` 在**同一 populationRandom** 上生成 8 次，
	 * 位置紧随湖泊（`:201-203`），即 canonical `aet:468-497 → :499-503` 同流。
	 */
	public static DungeonBlocks ofOverworld(WorldGenLevel level) {
		net.minecraft.server.level.ServerLevel sharedLevel = level.getLevel().getServer().overworld();
		MiteSignatureData signatures = sharedLevel.getDataStorage().computeIfAbsent(MiteSignatureData.TYPE);
		if (signatures == null) {
			throw new IllegalStateException("MiteUnderworldDungeon: signature SavedData unavailable from shared (overworld) owner");
		}
		int day = MiteStructureWorldDay.fromTotalWorldTime(level.getLevel().getGameTime());
		return new DungeonBlocks() {
			@Override
			public boolean isAir(int x, int y, int z) {
				return level.getBlockState(new BlockPos(x, y, z)).isAir();
			}

			@Override
			public boolean isSolid(int x, int y, int z) {
				BlockState s = level.getBlockState(new BlockPos(x, y, z));
				var key = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock());
				return MiteMaterialContract.classify(key == null ? null : key.toString()).isSolid();
			}

			@Override
			public boolean isFalling(int x, int y, int z) {
				return isR196FallingRoof(level.getBlockState(new BlockPos(x, y, z)));
			}

			@Override
			public void setAir(int x, int y, int z) {
				level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
			}

			@Override
			public void setCobblestone(int x, int y, int z) {
				level.setBlock(new BlockPos(x, y, z), Blocks.COBBLESTONE.defaultBlockState(), 2);
			}

			@Override
			public void setMossyCobblestone(int x, int y, int z) {
				level.setBlock(new BlockPos(x, y, z), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 2);
			}

			@Override
			public void setChest(int x, int y, int z, Direction facing) {
				level.setBlock(new BlockPos(x, y, z),
						Blocks.CHEST.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing), 2);
			}

			@Override
			public void setSpawner(int x, int y, int z) {
				level.setBlock(new BlockPos(x, y, z), Blocks.SPAWNER.defaultBlockState(), 2);
			}

			@Override
			public boolean hasSpawner(int x, int y, int z) {
				return level.getBlockEntity(new BlockPos(x, y, z)) instanceof SpawnerBlockEntity;
			}

			@Override
			public void setSpawnerMob(int x, int y, int z, SpawnerMob mob) {
				if (!(level.getBlockEntity(new BlockPos(x, y, z)) instanceof SpawnerBlockEntity spawner)) {
					return;
				}
				net.minecraft.world.entity.EntityType<?> type =
						net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getOptional(spawnerEntityId(mob)).orElse(null);
				if (type != null) {
					spawner.setEntityId(type, level.getRandom());
				}
			}

			/** canonical {@code afp.pickMobSpawner:200-226} 主世界 danger 分支。 */
			@Override
			public SpawnerMob pickSpawner(Random rand, int y) {
				int danger;
				if (rand.nextInt(2) == 0) {
					danger = rand.nextInt(4);
				} else {
					danger = (int) Math.max(1.0F - y / 64.0F, 0.0F) * 4 + rand.nextInt(3) - rand.nextInt(3);
				}
				if (danger < 0) {
					danger = rand.nextInt(4);
				}
				return switch (danger) {
					case 0 -> SpawnerMob.ZOMBIE;
					case 1 -> SpawnerMob.GHOUL;
					case 2 -> SpawnerMob.SKELETON;
					case 3 -> SpawnerMob.SPIDER;
					case 4 -> SpawnerMob.WIGHT;
					case 5 -> SpawnerMob.DEMON_SPIDER;
					default -> SpawnerMob.HELLHOUND;
				};
			}

			@Override
			public void fillChest(int x, int y, int z, java.util.Random rand) {
				// canonical afp:164-169：放箱后 `yc.bY.b(rand)`（表尾随机附魔书）+ `mk.generateChestContents(...,8,null)`。
				synchronized (signatures.lock()) {
					MiteUnderworldLoot.Entry book = MiteUnderworldLoot.rollEnchantedBook(rand);
					if (!(level.getBlockEntity(new BlockPos(x, y, z))
							instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest)) {
						return; // BE 为 null：仅消费书随机
					}
					final net.minecraft.world.level.block.entity.ChestBlockEntity chestRef = chest;
					MiteStructureChestLoot.generateWithArtifact(rand, MiteDungeonLoot.CONTENTS,
							new MiteStructureChestLoot.Inventory() {
								private net.minecraft.world.item.ItemStack pending;

								@Override public int size() { return chestRef.getContainerSize(); }

								@Override public boolean signatureAdded(MiteStructureChestLoot.Entry entry) { return false; }

								@Override public void addSignature(MiteStructureChestLoot.Entry entry) {
									throw new IllegalStateException("No signatures in R196 dungeon table");
								}

								@Override
								public void prepare(MiteStructureChestLoot.Entry entry, int count, boolean damage) {
									net.minecraft.resources.Identifier id =
											net.minecraft.resources.Identifier.withDefaultNamespace(entry.canonicalItem());
									net.minecraft.world.item.Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM
											.getOptional(id)
											.or(() -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(
													net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", entry.canonicalItem())))
											.orElse(null);
									if (item == null) {
										// 未注册物品：已消费 Random，内容记录未完成（不回退默认）。
										this.pending = null;
										return;
									}
									net.minecraft.world.item.ItemStack stack =
											new net.minecraft.world.item.ItemStack(item, count);
									if ("enchanted_book".equals(entry.canonicalItem()) && book.book() != null) {
										MiteUnderworldItems.applyBookEnchantment(
												level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT),
												stack, book.book());
									}
									if (damage) {
										MiteUnderworldItems.applyRandomItemStackDamageForChest(stack);
									}
									this.pending = stack;
								}

								@Override public void write(int slot) {
									if (this.pending != null) {
										chestRef.setItem(slot, this.pending);
									}
								}
								@Override public void addArtifact(net.minecraft.world.item.ItemStack artifact, int slot) {
									chestRef.setItem(slot, artifact);
								}
							}, 8, true, day, y, null, null);
				}
			}
		};
	}

	/** canonical {@code afp.a(abw,Random,x,y,z)}。返回是否生成。 */
	public static boolean generate(DungeonBlocks blocks, Random rand, int x, int y, int z) {
		int height = 3;
		int rx = rand.nextInt(2) + 2;
		int rz = rand.nextInt(2) + 2;
		int openings = 0;

		for (int bx = x - rx - 1; bx <= x + rx + 1; bx++) {
			for (int by = y - 1; by <= y + height + 1; by++) {
				for (int bz = z - rz - 1; bz <= z + rz + 1; bz++) {
					boolean solid = blocks.isSolid(bx, by, bz);
					if (by == y - 1 && !solid) {
						return false;
					}
					if (by == y + height + 1) {
						if (!solid) {
							return false;
						}
						if (blocks.isFalling(bx, by, bz)) {
							return false;
						}
					}
					if ((bx == x - rx - 1 || bx == x + rx + 1 || bz == z - rz - 1 || bz == z + rz + 1)
							&& by == y && blocks.isAir(bx, by, bz) && blocks.isAir(bx, by + 1, bz)) {
						openings++;
					}
				}
			}
		}

		if (openings < 1 || openings > 5) {
			return false;
		}

		for (int bx = x - rx - 1; bx <= x + rx + 1; bx++) {
			for (int by = y + height; by >= y - 1; by--) {
				for (int bz = z - rz - 1; bz <= z + rz + 1; bz++) {
					if (bx != x - rx - 1 && by != y - 1 && bz != z - rz - 1
							&& bx != x + rx + 1 && by != y + height + 1 && bz != z + rz + 1) {
						blocks.setAir(bx, by, bz);
					} else if (by >= 0 && !blocks.isSolid(bx, by - 1, bz)) {
						blocks.setAir(bx, by, bz);
					} else if (blocks.isSolid(bx, by, bz)) {
						if (by == y - 1 && rand.nextInt(4) != 0) {
							blocks.setMossyCobblestone(bx, by, bz);
						} else {
							blocks.setCobblestone(bx, by, bz);
						}
					}
				}
			}
		}

		for (int c = 0; c < 2; c++) {
			for (int i = 0; i < 3; i++) {
				int bx = x + rand.nextInt(rx * 2 + 1) - rx;
				int bz = z + rand.nextInt(rz * 2 + 1) - rz;
				if (blocks.isAir(bx, y, bz)) {
					int sides = 0;
					Direction facing = null;
					if (blocks.isSolid(bx - 1, y, bz)) {
						sides++;
						facing = Direction.EAST; // canonical afp:172：墙在西 → 箱面朝东（meta 5）
					}
					if (blocks.isSolid(bx + 1, y, bz)) {
						sides++;
						facing = Direction.WEST; // meta 4
					}
					if (blocks.isSolid(bx, y, bz - 1)) {
						sides++;
						facing = Direction.SOUTH; // meta 3
					}
					if (blocks.isSolid(bx, y, bz + 1)) {
						sides++;
						facing = Direction.NORTH; // meta 2
					}
					if (sides == 1) {
						blocks.setChest(bx, y, bz, facing);
						// canonical afp:164-169：放箱后立即消费 yc.bY.b(rand) + generateChestContents。
						blocks.fillChest(bx, y, bz, rand);
						break;
					}
				}
			}
		}

		blocks.setSpawner(x, y, z);
		// canonical afp:195-198：刷怪笼实体存在时才 pickMobSpawner（分支由世界类型决定）。
		if (blocks.hasSpawner(x, y, z)) {
			blocks.setSpawnerMob(x, y, z, blocks.pickSpawner(rand, y));
		}
		return true;
	}
}
