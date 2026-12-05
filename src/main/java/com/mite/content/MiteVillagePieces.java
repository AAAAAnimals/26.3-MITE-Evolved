package com.mite.content;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * S1-066 结构准备：村庄工厂（canonical {@code aiy}，忠实移植）。
 *
 * <p>依原版 JAR `F828BC4C…4A3` `javap` 裁决：`aiy.a(ajj,List,Random,int,int,int,int,int)` 是**包装**，直接调用
 * {@code aiy.d(...)} 返回；`aiy.b(...)` 是包装，直接调用 {@code aiy.e(...)} 返回。此处 {@link #spawnBuilding}（=aiy.a 包装→d）
 * 与 {@link #spawnRoad}（=aiy.b 包装→e）即真实包装；{@code createBuilding}=aiy.c、{@code createBuildingGated}=aiy.d、{@code createRoadGated}=aiy.e。
 */
public final class MiteVillagePieces {
	private MiteVillagePieces() {
	}

	public static void register() {
		MiteStructureRegistry.registerPiece("ViBH", MiteVillageBlacksmith.class, MiteVillageBlacksmith::new);
		MiteStructureRegistry.registerPiece("ViDF", MiteVillageDualFarm.class, MiteVillageDualFarm::new);
		MiteStructureRegistry.registerPiece("ViF", MiteVillageFarm.class, MiteVillageFarm::new);
		MiteStructureRegistry.registerPiece("ViL", MiteVillageLamp.class, MiteVillageLamp::new);
		MiteStructureRegistry.registerPiece("ViPH", MiteVillageHouse.class, MiteVillageHouse::new);
		MiteStructureRegistry.registerPiece("ViSH", MiteVillageSmallHouse.class, MiteVillageSmallHouse::new);
		MiteStructureRegistry.registerPiece("ViSmH", MiteVillageSmithy.class, MiteVillageSmithy::new);
		MiteStructureRegistry.registerPiece("ViST", MiteVillageStable.class, MiteVillageStable::new);
		MiteStructureRegistry.registerPiece("ViS", MiteVillageStore.class, MiteVillageStore::new);
		MiteStructureRegistry.registerPiece("ViSR", MiteVillageRoad.class, MiteVillageRoad::new);
		MiteStructureRegistry.registerPiece("ViTRH", MiteVillageTwoStoryHouse.class, MiteVillageTwoStoryHouse::new);
	}

	/** canonical {@code aiy.a(Random,int):23-43}。 */
	public static List<MiteVillageWeightedEntry> weightedList(Random rand, int size) {
		List<MiteVillageWeightedEntry> l = new ArrayList<>();
		l.add(new MiteVillageWeightedEntry("ViSH", 4, MiteStructureRandom.range(rand, 2 + size, 4 + size * 2)));
		l.add(new MiteVillageWeightedEntry("ViST", 20, MiteStructureRandom.range(rand, 0 + size, 1 + size)));
		l.add(new MiteVillageWeightedEntry("ViBH", 20, MiteStructureRandom.range(rand, 0 + size, 2 + size)));
		l.add(new MiteVillageWeightedEntry("ViSmH", 3, MiteStructureRandom.range(rand, 2 + size, 5 + size * 3)));
		l.add(new MiteVillageWeightedEntry("ViPH", 15, MiteStructureRandom.range(rand, 0 + size, 2 + size)));
		l.add(new MiteVillageWeightedEntry("ViDF", 3, MiteStructureRandom.range(rand, 1 + size, 4 + size)));
		l.add(new MiteVillageWeightedEntry("ViF", 3, MiteStructureRandom.range(rand, 2 + size, 4 + size * 2)));
		l.add(new MiteVillageWeightedEntry("ViS", 15, MiteStructureRandom.range(rand, 0, 1 + size)));
		l.add(new MiteVillageWeightedEntry("ViTRH", 8, MiteStructureRandom.range(rand, 0 + size, 3 + size * 2)));
		l.removeIf(e -> e.maxCount == 0);
		return l;
	}

	/** canonical {@code aiy.a(List):45-58}。 */
	private static int weightSum(List<MiteVillageWeightedEntry> l) {
		boolean any = false;
		int sum = 0;
		for (MiteVillageWeightedEntry e : l) {
			if (e.maxCount > 0 && e.count < e.maxCount) {
				any = true;
			}
			sum += e.weight;
		}
		return any ? sum : -1;
	}

	/** canonical {@code aiy.a(ajj,ajd,List,Random,x,y,z,dir,depth):60-84}。 */
	private static MiteVillagePiece createEntry(MiteVillageStartPiece s, MiteVillageWeightedEntry e, List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir, int depth) {
		switch (e.kind) {
			case "ViSH":
				return MiteVillageSmallHouse.create(s, list, rand, x, y, z, dir, depth);
			case "ViST":
				return MiteVillageStable.create(s, list, rand, x, y, z, dir, depth);
			case "ViBH":
				return MiteVillageBlacksmith.create(s, list, rand, x, y, z, dir, depth);
			case "ViSmH":
				return MiteVillageSmithy.create(s, list, rand, x, y, z, dir, depth);
			case "ViPH":
				return MiteVillageHouse.create(s, list, rand, x, y, z, dir, depth);
			case "ViDF":
				return MiteVillageDualFarm.create(s, list, rand, x, y, z, dir, depth);
			case "ViF":
				return MiteVillageFarm.create(s, list, rand, x, y, z, dir, depth);
			case "ViS":
				return MiteVillageStore.create(s, list, rand, x, y, z, dir, depth);
			case "ViTRH":
				return MiteVillageTwoStoryHouse.create(s, list, rand, x, y, z, dir, depth);
			default:
				return null;
		}
	}

	/** canonical {@code aiy.c(ajj,List,Random,x,y,z,dir,depth):86-121}。 */
	private static MiteVillagePiece createBuilding(MiteVillageStartPiece s, List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir, int depth) {
		int w = weightSum(s.weightedList);
		if (w <= 0) {
			return null;
		}
		int n = 0;
		while (n < 5) {
			n++;
			int r = rand.nextInt(w);
			for (MiteVillageWeightedEntry e : s.weightedList) {
				r -= e.weight;
				if (r < 0) {
					if (!e.canPlaceAt(depth) || (e == s.usedEntry && s.weightedList.size() > 1)) {
						break;
					}
					MiteVillagePiece p = createEntry(s, e, list, rand, x, y, z, dir, depth);
					if (p != null) {
						e.count++;
						s.usedEntry = e;
						if (!e.hasRemaining()) {
							s.weightedList.remove(e);
						}
						return p;
					}
				}
			}
		}
		MiteStructureBoundingBox bb = MiteVillageLamp.createBox(s, list, rand, x, y, z, dir);
		return bb != null ? new MiteVillageLamp(s, depth, rand, bb, dir) : null;
	}

	/**
	 * canonical {@code aiy.a(ajj,List,Random,x,y,z,dir,depth)}（**包装**，直接调用 {@code aiy.d}）——生成建筑。
	 */
	public static MiteStructurePiece spawnBuilding(MiteVillageStartPiece s, List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir, int depth) {
		// canonical aiy.d:123-147
		if (depth > 50) {
			return null;
		}
		if (Math.abs(x - s.boundingBox().minX) <= 112 && Math.abs(z - s.boundingBox().minZ) <= 112) {
			MiteVillagePiece p = createBuilding(s, list, rand, x, y, z, dir, depth + 1);
			if (p != null) {
				MiteStructureBoundingBox b = p.boundingBox();
				int cx = (b.minX + b.maxX) / 2;
				int cz = (b.minZ + b.maxZ) / 2;
				int sx = b.maxX - b.minX;
				int sz = b.maxZ - b.minZ;
				int r = Math.max(sx, sz);
				if (s.biomesViable(cx, cz, r / 2 + 4)) {
					list.add(p);
					s.buildings.add(p);
					return p;
				}
			}
			return null;
		}
		return null;
	}

	/**
	 * canonical {@code aiy.b(ajj,List,Random,x,y,z,dir,depth)}（**包装**，直接调用 {@code aiy.e}）——生成路段。
	 */
	public static MiteStructurePiece spawnRoad(MiteVillageStartPiece s, List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir, int depth) {
		// canonical aiy.e:149-174
		if (depth > 3 + s.size) {
			return null;
		}
		if (Math.abs(x - s.boundingBox().minX) <= 112 && Math.abs(z - s.boundingBox().minZ) <= 112) {
			MiteStructureBoundingBox bb = MiteVillageRoad.createBox(s, list, rand, x, y, z, dir);
			if (bb != null && bb.minY > 10) {
				MiteVillageRoad road = new MiteVillageRoad(s, depth, rand, bb, dir);
				int cx = (bb.minX + bb.maxX) / 2;
				int cz = (bb.minZ + bb.maxZ) / 2;
				int sx = bb.maxX - bb.minX;
				int sz = bb.maxZ - bb.minZ;
				int r = Math.max(sx, sz);
				if (s.biomesViable(cx, cz, r / 2 + 4)) {
					list.add(road);
					s.roads.add(road);
					return road;
				}
			}
			return null;
		}
		return null;
	}
}
