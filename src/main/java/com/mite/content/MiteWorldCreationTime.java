package com.mite.content;

import com.mojang.serialization.Codec;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * R196 **世界创建时刻**的端口持久化载体（主线10 `#31 天气种子源`）。
 *
 * <pre>
 * js:1281    this.x.setWorldCreationTime(System.currentTimeMillis());   // 世界建立时播种
 * js:1282    this.x.setNanotime(this.x.calcChecksum());                 // 与 nanotime 校验和同点重算
 * abw:132/147 构造参数 world_creation_time → this.x.setWorldCreationTime(world_creation_time);
 * WorldInfoShared:38       public long world_creation_time;
 * WorldInfoShared:201-206  若 initialized：从 NBT 读 "world_creation_time"；**缺键 ⇒ is_valid_MITE_world = false**
 * WorldInfoShared:324-325  非 0 则写回 NBT ⇒ **随存档持久**
 * abw:6356   generateWeatherEvents 的种子 = getWorldCreationTime() + 维度 id × 938473 + day
 * aee:217-218 区块校验和含 effective_world_creation_time（仅主世界）
 * </pre>
 *
 * <p><b>裁定（2026-10-14 A 窗批次十二，取代旧「每次会话重新播种」登记）</b>：{@code js:1281} 只在世界**建立**
 * 时播种，随后该值经 {@code WorldInfoShared} 的 NBT 键**持久**（构造参数 {@code abw:147} 亦由存档读入；
 * 加载期 {@code WorldInfoShared:201-206} 用存档值覆盖本次会话的临时值）⇒ R196 的该值是**每存档稳定**的
 * 世界身份值：① 天气种子（{@code abw:6356}）跨会话一致；② 区块校验和（{@code aee:217-218}）稳定；
 * ③ 客户端由登录/重生包（{@code hn:81}/{@code bcw:149/848}）获得同一值。
 * 端口旧实现（{@link MiteWeather} 的 {@code WeakHashMap + currentTimeMillis()}）**每会话重播种** ⇒ 天气/
 * 校验和会跨会话漂移，**不忠实**；现改由本 SavedData 承载（首次访问为 0 时播种一次，此后随存档持久）。
 *
 * <p><b>登记（世界身份校验，O-145/10-10）</b>：R196 的 {@code nanotime = calcChecksum()} 与
 * {@code WorldInfoShared.is_valid_MITE_world}（默认 {@code true}；8 处校验失败置 {@code false}，含 {@code :205}
 * 「缺 {@code world_creation_time} 键」）端口未移植。**关键事实**：该标志唯一消费点是 {@code als.isValidMITEWorld():329}，
 * 而该 getter 在已验证 canonical 子集里**没有任何调用点** ⇒ 无效世界在 R196 中并无额外行为分支
 * （只是标志本身）。因此端口**不需要**为无效身份发明时间/天气分支。
 * 差异登记：缺键时 R196 置**无效**，端口 {@link #worldCreationTime()} **播种**一个稳定值（既有裁定：天气种子跨会话稳定）；
 * 对旧档/外来档的影响 = 端口会为其建立创建时刻并持久化，而非标记无效。
 */
public final class MiteWorldCreationTime extends SavedData {
	public static final Codec<MiteWorldCreationTime> CODEC = Codec.LONG.xmap(
			MiteWorldCreationTime::new,
			data -> data.millis);

	public static final SavedDataType<MiteWorldCreationTime> TYPE = new SavedDataType<>(
			Identifier.fromNamespaceAndPath("mite", "world_creation_time"),
			MiteWorldCreationTime::new,
			CODEC,
			DataFixTypes.LEVEL);

	/** 0 = 尚未播种（canonical `WorldInfoShared:201-206` 的「缺键」情形）。 */
	private long millis;

	public MiteWorldCreationTime() {
		this.millis = 0L;
	}

	private MiteWorldCreationTime(long millis) {
		this.millis = millis;
	}

	/** 是否已播种（供守卫/自检）。 */
	public boolean seeded() {
		return this.millis != 0L;
	}

	/**
	 * canonical {@code js:1281}：世界建立时播种一次（{@code System.currentTimeMillis()}），此后随存档持久。
	 */
	public long worldCreationTime() {
		if (this.millis == 0L) {
			this.millis = System.currentTimeMillis();
			this.setDirty();
		}

		return this.millis;
	}

	/** 新世界显式播种（等价 canonical {@code js:1281}）。 */
	public void seed(long millis) {
		this.millis = millis;
		this.setDirty();
	}

	/** 世界级共享存储（R196 {@code WorldInfoShared} 挂在主世界；与 {@link MiteWorldInfoData} 同址）。 */
	public static MiteWorldCreationTime of(Level level) {
		// A-63: the overworld's chunkSource/storage already exists at ServerLevel constructor TAIL,
		// but MinecraftServer registers that very level only after the constructor returns.
		// Select the constructing overworld itself; other dimensions still share its stored value.
		ServerLevel overworld = level instanceof ServerLevel serverLevel && serverLevel.dimension().equals(Level.OVERWORLD)
				? serverLevel : level.getServer().overworld();
		return overworld.getDataStorage().computeIfAbsent(TYPE);
	}

	/** 便捷：主世界创建时刻（毫秒）。 */
	public static long of(ServerLevel level) {
		return of((Level) level).worldCreationTime();
	}
}
