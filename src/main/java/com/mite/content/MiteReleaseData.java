package com.mite.content;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.SavedDataStorage;

import java.nio.file.Path;
import java.util.Set;

/**
 * S1-066 世界最早 MITE 版本保存（canonical {@code WorldInfoShared}）。
 *
 * <p>canonical 依据：{@code WorldInfoShared:31} 默认字段 196；{@code :132-136} NBT 读取**字段存在取原 int，缺字段为 0**（非 196）并附旧 invalid 标记；
 * {@code :285} 保存该 int；{@code als:308-321} 共享访问。消费同一最早版本：{@code aem:196}(139)、{@code aeq:348}(166)、{@code aet:178/179}(165/168)、
 * {@code aet:290}(139 网络)、{@code aet:302}(189 砂)。**只保存/提供原 int，不取最新版本覆盖最早；不移植原 invalid/防作弊拒绝系统。**
 *
 * <p>来源白名单（现代适配契约，非原 invalid）：仅 {@code created_r196}（明确新建 196）与 {@code migrated_legacy}（明确 canonical 旧 NBT 迁移）
 * 为 known；空串/拼错/任意来源一律 unknown 且 Codec 报错。{@code createNewR196} 只 196；迁移保原 int（不标 created）。
 *
 * <p>写入边界：**不提供无条件 null 即写**。显式初始化须有可检查的文件不存在证明（受控存储目录 {@code <dataDir>/mite/release.dat}）；
 * 已有文件而 {@code get==null}（损坏/坏 Codec）一律拒写并抛具体异常；候选 null/unknown 拒写；已有有效值保留且不新增 dirty。
 */
public final class MiteReleaseData extends SavedData {
	public static final int R196_NEW_WORLD_RELEASE = 196;
	public static final String ORIGIN_CREATED = "created_r196";
	public static final String ORIGIN_MIGRATED = "migrated_legacy";
	public static final String ORIGIN_UNKNOWN = "unknown";
	private static final Set<String> KNOWN_ORIGINS = Set.of(ORIGIN_CREATED, ORIGIN_MIGRATED);

	/** 仅接受白名单来源；否则解码报错（不保留为可消费 unknown）。 */
	private static final Codec<String> ORIGIN_CODEC = Codec.STRING.comapFlatMap(
			s -> KNOWN_ORIGINS.contains(s) ? DataResult.success(s) : DataResult.error(() -> "MiteReleaseData: unknown origin " + s),
			s -> s);

	public static final Codec<MiteReleaseData> CODEC = RecordCodecBuilder.<MiteReleaseData>create(inst -> inst.group(
			Codec.INT.fieldOf("earliest_miter_release").forGetter(MiteReleaseData::rawRelease),
			ORIGIN_CODEC.fieldOf("origin").forGetter(MiteReleaseData::origin),
			Codec.INT.optionalFieldOf("latest_miter_release", R196_NEW_WORLD_RELEASE).forGetter(MiteReleaseData::latestRelease))
			.apply(inst, MiteReleaseData::new))
			.validate(d -> (ORIGIN_CREATED.equals(d.origin) && d.earliestMiterRelease != R196_NEW_WORLD_RELEASE)
					? DataResult.error(() -> "MiteReleaseData: created origin requires release " + R196_NEW_WORLD_RELEASE)
					: DataResult.success(d));

	/** 缺字段/坏文件/坏来源解码失败 -> null（调用方不得当新建覆盖）；默认构造供应商返回 unknown。 */
	public static final SavedDataType<MiteReleaseData> TYPE = new SavedDataType<>(
			Identifier.fromNamespaceAndPath("mite", "release"),
			() -> new MiteReleaseData(0, ORIGIN_UNKNOWN),
			CODEC, net.minecraft.util.datafix.DataFixTypes.LEVEL);

	private final int earliestMiterRelease;
	private final String origin;
	private final int latestMiterRelease;

	private MiteReleaseData(int earliestMiterRelease, String origin) {
		this(earliestMiterRelease, origin, R196_NEW_WORLD_RELEASE);
	}

	private MiteReleaseData(int earliestMiterRelease, String origin, int latestMiterRelease) {
		this.earliestMiterRelease = earliestMiterRelease;
		this.origin = origin == null ? ORIGIN_UNKNOWN : origin;
		// WorldInfoShared:160-161 only advances history; no invalid-world rejection is ported.
		this.latestMiterRelease = Math.max(latestMiterRelease, R196_NEW_WORLD_RELEASE);
	}

	public int latestRelease() { return latestMiterRelease; }

	/** aa:54-68, data/display only: no compatibility or anti-cheat gate. */
	public String versionsDescription() {
		return earliestMiterRelease == latestMiterRelease
				? "This world has been played in MITE R" + earliestMiterRelease + " only"
				: "This world has been played in MITE releases R" + earliestMiterRelease + " to R" + latestMiterRelease;
	}

	public static MiteReleaseData migrateLegacyHistory(int earliest, int latest) {
		return new MiteReleaseData(earliest, ORIGIN_MIGRATED, latest);
	}

	/** 显式新建（仅调用方证明“新建且选用 R196 生成器”时）：只 196。 */
	public static MiteReleaseData createNewR196() {
		return new MiteReleaseData(R196_NEW_WORLD_RELEASE, ORIGIN_CREATED);
	}

	/** 明确 canonical 旧 NBT **字段存在**的迁移：保原 int（origin=migrated_legacy，不标 created）。 */
	public static MiteReleaseData migrateLegacyPresent(int rawRelease) {
		return new MiteReleaseData(rawRelease, ORIGIN_MIGRATED);
	}

	/** 明确 canonical 旧 NBT **缺字段**的迁移：导入 0（origin=migrated_legacy）。 */
	public static MiteReleaseData migrateLegacyMissingField() {
		return new MiteReleaseData(0, ORIGIN_MIGRATED);
	}

	/** unknown（不写 196，不可消费）。 */
	public static MiteReleaseData unknown() {
		return new MiteReleaseData(0, ORIGIN_UNKNOWN);
	}

	public boolean isKnown() {
		return KNOWN_ORIGINS.contains(this.origin);
	}

	public String origin() {
		return this.origin;
	}

	public int rawRelease() {
		return this.earliestMiterRelease;
	}

	/** 供生成器消费：unknown 抛异常，绝不默认 196。 */
	public int requireKnown() {
		if (!this.isKnown()) {
			throw new IllegalStateException("MiteReleaseData: earliest release unknown (not usable for R196 generation)");
		}
		return this.earliestMiterRelease;
	}

	// ===== 受控存储路径（句柄 MiteReleaseStore 使用；本类不提供任意 storage/path 二元初始化入口） =====
	/** 受控数据目录下的存储文件路径（据 SavedDataStorage 派生：{@code <dataDir>/mite/release.dat}）。 */
	public static Path storageFile(Path dataDir) {
		return dataDir.resolve("mite").resolve("release.dat");
	}
}
