package com.mite.content;

import java.util.List;
import java.util.Random;

/** R196 {@code agp.a}: centralized component construction dispatch. */
public final class MiteNetherFortressDispatcher {
	private MiteNetherFortressDispatcher() {}

	/**
	 * Creates a component using the canonical class token.  Unsupported
	 * tokens fail explicitly; the fallback piece is reserved for the caller's
	 * {@code ahc} exhaustion path and is never substituted here.
	 */
	public static MiteStructurePiece create(String canonicalClass, List<MiteStructurePiece> pieces,
			Random random, int x, int y, int z, int orientation, int depth) {
		return switch (canonicalClass) {
			case "ags" -> MiteNetherFortressBridge.create(pieces, random, x, y, z, orientation, depth);
			case "agq" -> MiteNetherFortressCrossing.create(pieces, x, y, z, orientation, depth);
			case "ahe" -> MiteNetherFortressSmallRoom.create(pieces, x, y, z, orientation, depth);
			case "ahf" -> MiteNetherFortressStairsRoom.create(pieces, x, y, z, orientation, depth);
			case "ahb" -> MiteNetherFortressCorridor.create(pieces, x, y, z, orientation, depth);
			case "agv" -> MiteNetherFortressHall.create(pieces, x, y, z, orientation, depth);
			case "agy" -> MiteNetherFortressCastleStart.create(pieces, x, y, z, orientation, depth);
			case "agw" -> MiteNetherFortressCastleCorridor.create(pieces, x, y, z, orientation, depth);
			case "agz" -> MiteNetherFortressChestRoom.create(pieces, random, x, y, z, orientation, depth);
			case "agx" -> MiteNetherFortressChestRoomMirror.create(pieces, random, x, y, z, orientation, depth);
			case "agt" -> MiteNetherFortressCastleStairs.create(pieces, x, y, z, orientation, depth);
			case "agu" -> MiteNetherFortressLongCorridor.create(pieces, x, y, z, orientation, depth);
			case "aha" -> MiteNetherFortressLargeHall.create(pieces, x, y, z, orientation, depth);
			default -> throw new IllegalArgumentException("Unknown R196 fortress component: " + canonicalClass);
		};
	}
}
