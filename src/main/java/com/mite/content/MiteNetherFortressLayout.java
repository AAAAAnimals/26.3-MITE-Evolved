package com.mite.content;

import java.util.List;
import java.util.Random;

/** R196 fortress component layout methods and ahc:81-142 connection dispatch. */
final class MiteNetherFortressLayout {
	private MiteNetherFortressLayout() { }

	static void expand(MiteStructurePiece piece, MiteStructurePiece root,
			MiteNetherFortressComponentPools pools, List<MiteStructurePiece> pieces,
			List<MiteStructurePiece> pending, Random random) {
		String id = MiteStructureRegistry.idForPiece(piece);
		switch (id) {
			case "NeBS" -> connect(piece, root, pools, pieces, pending, random, 0, 1, 3, false);
			case "NeBCr", "NeStart" -> {
				connect(piece, root, pools, pieces, pending, random, 0, 8, 3, false);
				connect(piece, root, pools, pieces, pending, random, 1, 3, 8, false);
				connect(piece, root, pools, pieces, pending, random, 2, 3, 8, false);
			}
			case "NeRC" -> {
				connect(piece, root, pools, pieces, pending, random, 0, 2, 0, false);
				connect(piece, root, pools, pieces, pending, random, 1, 0, 2, false);
				connect(piece, root, pools, pieces, pending, random, 2, 0, 2, false);
			}
			case "NeSR" -> connect(piece, root, pools, pieces, pending, random, 2, 6, 2, false);
			case "NeCE" -> connect(piece, root, pools, pieces, pending, random, 0, 5, 3, true);
			case "NeSC", "NeCCS" -> connect(piece, root, pools, pieces, pending, random, 0, 1, 0, true);
			case "NeSCSC" -> {
				connect(piece, root, pools, pieces, pending, random, 0, 1, 0, true);
				connect(piece, root, pools, pieces, pending, random, 1, 0, 1, true);
				connect(piece, root, pools, pieces, pending, random, 2, 0, 1, true);
			}
			case "NeSCRT" -> connect(piece, root, pools, pieces, pending, random, 2, 0, 1, true);
			case "NeSCLT" -> connect(piece, root, pools, pieces, pending, random, 1, 0, 1, true);
			case "NeCTB" -> {
				int offset = piece.coordBaseMode == 1 || piece.coordBaseMode == 2 ? 5 : 1;
				connect(piece, root, pools, pieces, pending, random, 1, 0, offset, random.nextInt(8) > 0);
				connect(piece, root, pools, pieces, pending, random, 2, 0, offset, random.nextInt(8) > 0);
			}
			case "NeCSR" -> {
				connect(piece, root, pools, pieces, pending, random, 0, 5, 3, true);
				connect(piece, root, pools, pieces, pending, random, 0, 5, 11, true);
			}
			case "NeMT", "NeBEF" -> { }
			default -> throw new IllegalArgumentException("Unknown fortress layout: " + id);
		}
	}

	private static void connect(MiteStructurePiece piece, MiteStructurePiece root,
			MiteNetherFortressComponentPools pools, List<MiteStructurePiece> pieces,
			List<MiteStructurePiece> pending, Random random, int exit, int a, int b, boolean castle) {
		MiteStructureBoundingBox box = piece.boundingBox();
		int direction = piece.coordBaseMode, x, y, z;
		if (direction < 0 || direction > 3) return;
		if (exit == 0) {
			y = box.minY + b;
			x = switch (direction) { case 0, 2 -> box.minX + a; case 1 -> box.minX - 1; default -> box.maxX + 1; };
			z = switch (direction) { case 0 -> box.maxZ + 1; case 2 -> box.minZ - 1; default -> box.minZ + a; };
		} else {
			y = box.minY + a;
			if (direction == 0 || direction == 2) {
				x = exit == 1 ? box.minX - 1 : box.maxX + 1;
				z = box.minZ + b;
				direction = exit == 1 ? 1 : 3;
			} else {
				x = box.minX + b;
				z = exit == 1 ? box.minZ - 1 : box.maxZ + 1;
				direction = exit == 1 ? 2 : 0;
			}
		}
		if (Math.abs(x - root.boundingBox().minX) <= 112 && Math.abs(z - root.boundingBox().minZ) <= 112) {
			MiteStructurePiece child = pools.create(castle, pieces, random, x, y, z, direction, piece.depth() + 1);
			if (child != null) { pieces.add(child); pending.add(child); }
		} else {
			// ahc:96 returns this piece without adding it to either list; its seed draw still occurs.
			MiteNetherFortressEnd.create(pieces, random, x, y, z, direction, piece.depth());
		}
	}
}
