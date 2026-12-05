package com.mite.content;

import java.util.List;
import java.util.Random;

/** S1-066 结构准备：矿井组件工厂（canonical {@code agh}，忠实移植 100 分支与 ±80/深度门；不含放置）。 */
public final class MiteMineshaftPieces {
	private MiteMineshaftPieces() {
	}

	/** canonical {@code agh.a():59-64}。 */
	public static void register() {
		MiteStructureRegistry.registerPiece("MSCorridor", MiteMineshaftCorridor.class, MiteMineshaftCorridor::new);
		MiteStructureRegistry.registerPiece("MSCrossing", MiteMineshaftCrossing.class, MiteMineshaftCrossing::new);
		MiteStructureRegistry.registerPiece("MSRoom", MiteMineshaftRoom.class, MiteMineshaftRoom::new);
		MiteStructureRegistry.registerPiece("MSStairs", MiteMineshaftStairs.class, MiteMineshaftStairs::new);
	}

	/** canonical {@code agh.a(List,Random,x,y,z,dir,depth):66-86}。 */
	private static MiteStructurePiece createPiece(List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir, int depth) {
		int var7 = rand.nextInt(100);
		if (var7 >= 80) {
			MiteStructureBoundingBox bb = MiteMineshaftCrossing.createBox(list, rand, x, y, z, dir);
			if (bb != null) {
				return new MiteMineshaftCrossing(depth, rand, bb, dir);
			}
		} else if (var7 >= 70) {
			MiteStructureBoundingBox bb = MiteMineshaftStairs.createBox(list, rand, x, y, z, dir);
			if (bb != null) {
				return new MiteMineshaftStairs(depth, rand, bb, dir);
			}
		} else {
			MiteStructureBoundingBox bb = MiteMineshaftCorridor.createBox(list, rand, x, y, z, dir);
			if (bb != null) {
				return new MiteMineshaftCorridor(depth, rand, bb, dir);
			}
		}
		return null;
	}

	/** canonical {@code agh.b(start,list,random,x,y,z,dir,depth):88-104} + 公开别名 {@code a(...):106-108}。 */
	public static MiteStructurePiece create(MiteStructurePiece start, List<MiteStructurePiece> list, Random rand, int x, int y, int z, int dir, int depth) {
		if (depth > 8) {
			return null;
		}
		if (Math.abs(x - start.boundingBox().minX) <= 80 && Math.abs(z - start.boundingBox().minZ) <= 80) {
			MiteStructurePiece piece = createPiece(list, rand, x, y, z, dir, depth + 1);
			if (piece != null) {
				list.add(piece);
				piece.layout(start, list, rand);
			}
			return piece;
		}
		return null;
	}
}
