package com.mite.content;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * S1-066 结构准备：start/piece 类型注册表（canonical {@code air} 的等价）。
 *
 * <p>记录 id↔类型映射。未注册类型的 id 查找为 null（ck:15-16 在写字符串时拒绝）；
 * 读时构造失败返回 null，由调用端记录日志并按原容器位置保留。</p>
 */
public final class MiteStructureRegistry {
	private static final Map<String, Supplier<MiteStructureStart>> START_FACTORY = new HashMap<>();
	private static final Map<Class<?>, String> START_ID = new HashMap<>();
	private static final Map<String, Supplier<MiteStructurePiece>> PIECE_FACTORY = new HashMap<>();
	private static final Map<Class<?>, String> PIECE_ID = new HashMap<>();

	private MiteStructureRegistry() {
	}

	public static void registerStart(String id, Class<? extends MiteStructureStart> cls, Supplier<MiteStructureStart> factory) {
		START_FACTORY.put(id, factory);
		START_ID.put(cls, id);
	}

	public static void registerPiece(String id, Class<? extends MiteStructurePiece> cls, Supplier<MiteStructurePiece> factory) {
		PIECE_FACTORY.put(id, factory);
		PIECE_ID.put(cls, id);
	}

	public static String idForStart(MiteStructureStart s) {
		return START_ID.get(s.getClass());
	}

	public static String idForPiece(MiteStructurePiece p) {
		return PIECE_ID.get(p.getClass());
	}

	public static MiteStructureStart createStart(String id) {
		Supplier<MiteStructureStart> s = START_FACTORY.get(id);
		try {
			return s == null ? null : s.get();
		} catch (Exception failure) {
			System.getLogger(MiteStructureRegistry.class.getName()).log(System.Logger.Level.WARNING,
					"Failed Start with id " + id);
			com.mite.MiteMod.LOGGER.error("[mite] MiteStructureRegistry failure", failure);
			return null;
		}
	}

	public static MiteStructurePiece createPiece(String id) {
		Supplier<MiteStructurePiece> s = PIECE_FACTORY.get(id);
		try {
			return s == null ? null : s.get();
		} catch (Exception failure) {
			System.getLogger(MiteStructureRegistry.class.getName()).log(System.Logger.Level.WARNING,
					"Failed Piece with id " + id);
			com.mite.MiteMod.LOGGER.error("[mite] MiteStructureRegistry failure", failure);
			return null;
		}
	}

	static {
		// canonical air 静态块：b(agm,"Mineshaft") / b(aix,"Village") / b(ahr,"Stronghold") / b(ahi,"Temple")；
		// 组件注册见 agh.a()/ahj.a() 等。
		registerStart("Mineshaft", MiteMineshaftStart.class, MiteMineshaftStart::new);
		MiteMineshaftPieces.register();
		registerStart("Village", MiteVillageStart.class, MiteVillageStart::new);
		registerPiece("ViW", MiteVillageWellPiece.class, MiteVillageWellPiece::new);
		registerPiece("ViStart", MiteVillageStartPiece.class, MiteVillageStartPiece::new);
		MiteVillagePieces.register();
		registerStart("Stronghold", MiteStrongholdStart.class, MiteStrongholdStart::new);
		MiteStrongholdPieces.register();
		registerStart("Temple", MiteTempleStart.class, MiteTempleStart::new);
		registerPiece("TeDP", MiteDesertTemplePiece.class, MiteDesertTemplePiece::new);
		registerPiece("TeJP", MiteJungleTemplePiece.class, MiteJungleTemplePiece::new);
		registerPiece("TeSH", MiteWitchHutPiece.class, MiteWitchHutPiece::new);
		// R196 agr / agp:25: terminal fortress fallback piece; canonical id is NeBEF.
		registerPiece("NeBEF", MiteNetherFortressEnd.class, MiteNetherFortressEnd::new);
		registerStart("Fortress", MiteNetherFortressStart.class, MiteNetherFortressStart::new);
		registerPiece("NeStart", MiteNetherFortressStartPiece.class, MiteNetherFortressStartPiece::new);
		registerPiece("NeBS", MiteNetherFortressBridge.class, MiteNetherFortressBridge::new);
		registerPiece("NeBCr", MiteNetherFortressCrossing.class, MiteNetherFortressCrossing::new);
		registerPiece("NeRC", MiteNetherFortressSmallRoom.class, MiteNetherFortressSmallRoom::new);
		registerPiece("NeSR", MiteNetherFortressStairsRoom.class, MiteNetherFortressStairsRoom::new);
		registerPiece("NeCCS", MiteNetherFortressCastleStairs.class, MiteNetherFortressCastleStairs::new);
		registerPiece("NeMT", MiteNetherFortressCorridor.class, MiteNetherFortressCorridor::new);
		registerPiece("NeCE", MiteNetherFortressHall.class, MiteNetherFortressHall::new);
		registerPiece("NeSC", MiteNetherFortressCastleStart.class, MiteNetherFortressCastleStart::new);
		registerPiece("NeSCSC", MiteNetherFortressCastleCorridor.class, MiteNetherFortressCastleCorridor::new);
		registerPiece("NeSCRT", MiteNetherFortressChestRoom.class, MiteNetherFortressChestRoom::new);
		registerPiece("NeSCLT", MiteNetherFortressChestRoomMirror.class, MiteNetherFortressChestRoomMirror::new);
		registerPiece("NeCTB", MiteNetherFortressLongCorridor.class, MiteNetherFortressLongCorridor::new);
		registerPiece("NeCSR", MiteNetherFortressLargeHall.class, MiteNetherFortressLargeHall::new);
	}
}
