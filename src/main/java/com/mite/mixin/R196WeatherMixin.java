package com.mite.mixin;

import com.mite.content.MiteAiWorld;
import com.mite.content.MiteLakeWorldAdapter;
import com.mite.content.MiteMoon;
import com.mite.content.MitePortalContract;
import com.mite.content.MiteSurfaceSnow;
import com.mite.content.MiteTimeForwardingRuntime;
import com.mite.content.MiteWeather;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.saveddata.WeatherData;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 天气循环（{@code abw.generateWeatherEvents:6345-6378} + {@code abw.o():3326-3361} 逐 tick 应用）。
 *
 * <p><b>A08 修复（强度链 + 客户端交付）</b>：现代 {@code advanceWeatherCycle} 被取消后，原先只写
 * {@code WeatherData} 布尔值，跳过了 {@code ServerLevel:760-799} 的**雨/雷强度渐变与广播**，而现代
 * {@code Level:939-945 isRaining/isThundering} **读强度阈值**（{@code getRainLevel(1)>0.2} /
 * {@code getThunderLevel(1)>0.9}）→ 事件进入雨/雷却不改变世界降水判据或客户端视觉。本 mixin 现按
 * canonical {@code abw.o()} 补齐：每 tick 以 ±0.01 由 R196 布尔值（{@code is_precipitating}/{@code is_storming}）
 * 逼近强度并夹取 0..1，随后**照现代语义广播**（强度变化 → 当前维度玩家；开始/停止降雨 → 全体玩家）。
 *
 * <pre>
 * abw.o():3326-3361（!this.t.g 即主世界）
 *   m = n;  n += (isPrecipitating(false) ? 0.01 : -0.01);  n = clamp(n, 0, 1)   // 降雨强度
 *   o = p;  p += (isThundering(false)    ? 0.01 : -0.01);  p = clamp(p, 0, 1)   // 雷暴强度
 * </pre>
 *
 * <p><b>登记（近似/未完成）</b>：R196 种子源为「世界创建时间 + 维度 id × 938473 + day」，端口以
 * {@link MiteWeather} 记录本次会话创建时刻替代（同结构、不同具体天气日）；{@code rainTime}/{@code thunderTime}
 * 恒置 0（R196 无对应计数）；{@code clearWeatherTime} 不消费（R196 无 clear 概念）。血月/睡眠链依赖的
 * {@code isRaining} 现由本 mixin 维护的强度正确支撑。
 */
@Mixin(ServerLevel.class)
public abstract class R196WeatherMixin {
	/**
	 * canonical {@code abw:53} {@code private int O;}（mood sound 倒计时），**字段默认 0**，
	 * 由世界构造器第一条语句赋值（服务端 {@code abw.java:193}、客户端 {@code :140}，
	 * 均调 {@code getNextAmbientTickCountdown(true)} = {@code s.nextInt(12000)}，{@code abw.java:121-123}）。
	 * <ul>
	 *   <li>A-62：该首抽现由 {@link #mite$r196InitAmbientCountdown(CallbackInfo)} 在 {@code ServerLevel}
	 *       构造末尾复刻（见该方法注释）；{@code -1} 只作为「构造注入未跑到」的兜底哨兵，
	 *       此时退回首个 tick 抽取（旧行为，属登记过的偏差）。</li>
	 *   <li>每 tick 递减（{@code abw:3436-3438}）；为 0 时本次 chunk 扫描吃一次 LCG 播 cave 环境音，
	 *       随后重置为 {@code nextInt(12000) + 6000}（{@code abw:121-123}）。</li>
	 * </ul>
	 */
	@Unique
	private int mite$r196AmbientCountdown = -1;

	/**
	 * A-62：canonical 在**服务端世界构造器里第一件事**就抽 {@code O}（{@code abw.java:186-193}：
	 * {@code this.O = this.getNextAmbientTickCountdown(true)}），随机源是 {@code abw.java:33}
	 * {@code public Random s = new Random()}——未播种、每世界一份、与区块/结构 RNG 无关。
	 *
	 * <p>现代 {@code Level.random}（{@code reference\mc-26.3-src\net\minecraft\world\level\Level.java:121}
	 * {@code protected final RandomSource random = RandomSource.create()}）同为**未播种的每世界随机源**，
	 * 语义等价（`RandomSource.create()` 不传种子即随机播种）。因此在 {@code ServerLevel} 构造末尾
	 * 复刻这一次首抽，使「世界随机流的第一次消费」回到构造期，而不是被推迟到首个 tick
	 * （推迟会让构造期/加载期其它消费者先抽走数值，等于换了一条流）。
	 *
	 * <p>证据边界：Mixin 只能在构造 {@code TAIL} 注入，canonical 是构造**开头**；据此假定
	 * {@code ServerLevel} 构造体内不消费 {@code random}（构造期世界生成走各自播种的 chunk RNG）。
	 * 该假定需游戏内验证（对照首个 mood 事件的 tick 位）。
	 */
	@Inject(method = "<init>", at = @At("TAIL"))
	private void mite$r196InitAmbientCountdown(CallbackInfo ci) {
		ServerLevel self = (ServerLevel) (Object) this;
		this.mite$r196AmbientCountdown = self.getRandom().nextInt(12000);
		this.mite$r196ApplyInitialWeather(self);
	}

	/**
	 * A-63：canonical {@code abw:265 → :3313-3324} 在构造期按即时schedule初始化当前强度0/1。
	 * previous强度仍保持字段初值0；首个正常o()才将构造后的当前强度复制给previous。
	 */
	@Unique
	private boolean mite$r196InitialWeatherApplied = false;

	@Unique
	private void mite$r196ApplyInitialWeather(ServerLevel self) {
		if (!self.dimension().equals(Level.OVERWORLD)) {
			return;
		}
		long time = self.getOverworldClockTime();
		MiteWeather.Event event = MiteWeather.eventAt(self, time);
		boolean raining = event != null;
		boolean thundering = event != null && event.isStormingAt(time);
		WeatherData data = self.getWeatherData();
		data.setRaining(raining);
		data.setThundering(thundering);
		data.setRainTime(0);
		data.setThunderTime(0);
		LevelAccessor levels = (LevelAccessor) (Object) self;
		levels.mite$setRainLevel(raining ? 1.0F : 0.0F);
		levels.mite$setThunderLevel(raining && thundering ? 1.0F : 0.0F);
		this.mite$r196InitialWeatherApplied = true;
	}

	@Inject(method = "advanceWeatherCycle", at = @At("HEAD"), cancellable = true)
	private void mite$r196Weather(CallbackInfo ci) {
		ServerLevel self = (ServerLevel) (Object) this;
		ci.cancel();

		// R196 仅主世界有天气（abw.generateWeatherEvents:6345-6347 / updateWeatherFlags）。
		// 其余维度现代亦为 canHaveWeather()==false（强度恒 0、不更新不广播），直接返回即等价。
		if (!self.dimension().equals(Level.OVERWORLD)) {
			return;
		}

		boolean wasRaining = self.isRaining(); // 更新前（现代同：方法首行取 getRainLevel(1)>0.2）

		long time = self.getOverworldClockTime();
		MiteWeather.Event event = MiteWeather.eventAt(self, time);
		WeatherData data = self.getWeatherData();
		boolean raining = event != null; // abw.is_precipitating = current_weather_event != null
		boolean thundering = event != null && event.isStormingAt(time); // abw.is_storming

		data.setRaining(raining);
		data.setThundering(thundering);
		data.setRainTime(0);
		data.setThunderTime(0);

		LevelAccessor levels = (LevelAccessor) (Object) self;
		float previousHostRain = levels.mite$getRainLevel();
		float previousHostThunder = levels.mite$getThunderLevel();
		float oldRain;
		float newRain;
		float oldThunder;
		float newThunder;

		if (!this.mite$r196InitialWeatherApplied) {
			// Defensive fallback if constructor initialization was not applied. Normal worlds
			// already use their constructor-time values, even if the event changes at tick one.
			this.mite$r196InitialWeatherApplied = true;
			oldRain = raining ? 1.0F : 0.0F;
			oldThunder = raining && thundering ? 1.0F : 0.0F;
		} else {
			oldRain = previousHostRain;
			oldThunder = previousHostThunder;
		}
		// abw.o():3332-3360 promotes the old float to double, adds/subtracts 0.01,
		// casts to float, then clamps. A float 0.01F operand changes rounding.
		newRain = Mth.clamp((float) (oldRain + (raining ? 0.01 : -0.01)), 0.0F, 1.0F);
		newThunder = Mth.clamp((float) (oldThunder + (thundering ? 0.01 : -0.01)), 0.0F, 1.0F);

		levels.mite$setORainLevel(oldRain);
		levels.mite$setRainLevel(newRain);
		levels.mite$setOThunderLevel(oldThunder);
		levels.mite$setThunderLevel(newThunder);

		// 现代同步（ServerLevel:778-799）：强度变化 → 当前维度；开始/停止降雨 → 全体（含强度）。
		// Compare packets with the actual pre-tick host values, including a first-tick
		// saved-weather mismatch; interpolation above uses reconstructed canonical values.
		if (previousHostRain != newRain) {
			self.getServer().getPlayerList().broadcastAll(
					new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, newRain),
					self.dimension());
		}

		if (previousHostThunder != newThunder) {
			self.getServer().getPlayerList().broadcastAll(
					new ClientboundGameEventPacket(ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, newThunder),
					self.dimension());
		}

		if (wasRaining != self.isRaining()) {
			self.getServer().getPlayerList().broadcastAll(new ClientboundGameEventPacket(
					wasRaining ? ClientboundGameEventPacket.STOP_RAINING : ClientboundGameEventPacket.START_RAINING,
					0.0F));
			self.getServer().getPlayerList().broadcastAll(
					new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, newRain));
			self.getServer().getPlayerList().broadcastAll(
					new ClientboundGameEventPacket(ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, newThunder));
		}
	}

	// ======================================================================
	// canonical js.g() 的 chunk 链（js.java:942-1033）
	//
	// 顺序合同（不能重排）：pickup 无 → 待落沙(js:961) → thunder 先抽 nextInt(rarity) 后判天气
	// (js:962-972) → iceandsnow 每 chunk 一次 nextInt(16) + 一次 LCG 取列 (js:974-998) →
	// tickTiles 每「参与随机刻」的 section 固定 3 次 LCG (js:1000-1023) → 区块时间书签 (js:1025-1029)。
	// 全部位置量都由**同一** LCG 状态派生，与 R196 同序同量。
	// ======================================================================

	/** canonical {@code abw.java:25 protected int k = new Random().nextInt();}（LCG 状态，不持久化）。 */
	@Unique
	private int mite$r196Lcg;

	/** 懒初始化标志：canonical 在 ServerLevel 构造时就用 {@code new java.util.Random()} 初始化 {@code k}。 */
	@Unique
	private boolean mite$r196LcgInit;

	/**
	 * canonical 的 LCG 一步：{@code k = k * 3 + 1013904223; return k >> 2}（js.java:964-965 / 985-986 / 1008-1009）。
	 *
	 * <p>R196 用自建 32 位 LCG（不是 {@code java.util.Random}）派生「先 X、再 Z、最后 Y」的位序：
	 * {@code & 15} / {@code >> 8 & 15} / {@code >> 16 & 15}。这两点都是合同，不能换成 modern 的
	 * {@code getBlockRandomPos}（那条是 modern 的 {@code nextInt(16)} 三次，流不同）。
	 */
	@Unique
	private int mite$nextLcg() {
		if (!this.mite$r196LcgInit) {
			this.mite$r196Lcg = new java.util.Random().nextInt();
			this.mite$r196LcgInit = true;
		}

		this.mite$r196Lcg = this.mite$r196Lcg * 3 + 1013904223;
		return this.mite$r196Lcg >> 2;
	}

	/**
	 * 关掉 modern 的 {@code tickThunder}（ServerLevel:547-581）：它是 {@code nextInt(100000)} +
	 * {@code findLightningTargetAround} + 骷髅马陷阱 + 雨量二次判定，与 R196 {@code js:962-972} 完全不同。
	 * R196 的雷击已由下面 {@code tickChunk} 里的 canonical 链按「每 chunk 先抽 rarity 再判天气」承担。
	 */
	@Inject(method = "tickThunder", at = @At("HEAD"), cancellable = true)
	private void mite$r196NoModernThunder(LevelChunk chunk, CallbackInfo ci) {
		ci.cancel();
	}

	/**
	 * R196 的 chunk 链在**每一个世界**上执行（{@code bkz.java:42-60} 建 4 个 {@code js}/{@code jl} 世界，
	 * {@code jl extends js} 且不覆写 {@code g()}，因此 -2 地下世界 / -1 下界 / 0 主世界 / 1 末地都跑同一条
	 * {@code js.g():942-1033}）。
	 *
	 * <p>端口只接管已移植的三个 R196 维度：主世界、下界、地下世界（{@code MitePortalContract.UNDERWORLD_KEY}）。
	 * 末地（canonical id 1，{@code alp} 天空世界）尚未移植，仍走 modern {@code tickChunk}；这不影响其他世界的
	 * 随机流（每个世界有独立的 {@code s} 与 LCG {@code k}）。
	 */
	@Unique
	private static boolean mite$r196ChunkChainDimension(ServerLevel level) {
		return level.dimension().equals(Level.OVERWORLD)
				|| level.dimension().equals(Level.NETHER)
				|| level.dimension().equals(MitePortalContract.UNDERWORLD_KEY)
				// A-122：jl 不覆写 g()（jl.java:3），末地(id 1)同样跑 js.g():942-1033；非主世界天气/月相恒 false。
				|| level.dimension().equals(Level.END);
	}

	/**
	 * 三个 R196 维度的 {@code tickChunk} 现只做抑制：canonical 的 chunk 链由「玩家半径 7 集合」驱动（见下）。
	 *
	 * <p>modern 的差异（全部必须替换）：① 降水是 {@code nextInt(48)} 逐点、R196 是 {@code nextInt(16)} 一列；
	 * ② modern 每 section {@code tickSpeed} 次（默认 3 但可由 gamerule 改）、R196 **固定 3 次**；
	 * ③ modern 每种方块还各有 {@code fluidState.randomTick}，R196 没有；
	 * ④ modern 用 {@code getBlockRandomPos}（3 次 {@code nextInt(16)}），R196 用单一 LCG 位序。
	 */
	@Inject(method = "tickChunk", at = @At("HEAD"), cancellable = true)
	private void mite$r196ChunkTick(LevelChunk chunk, int tickSpeed, CallbackInfo ci) {
		ServerLevel self = (ServerLevel) (Object) this;
		if (!mite$r196ChunkChainDimension(self)) {
			return;
		}
		ci.cancel();
	}

	/**
	 * canonical {@code abw.C():3434-3438} + {@code js.g():947-1033} 的驱动壳。
	 *
	 * <p>现代没有「按玩家半径 7 枚举区块」的入口（{@code ServerChunkCache:395} 只对 block-ticking 集合调
	 * {@code ServerLevel.tickChunk}，{@code ServerLevel:502-545}）；canonical 的区块循环又在实体与 tile
	 * 实体 tick 之后（{@code js.g()} 先执行 {@code super.g()}）⇒ 端口把循环挂在 {@code ServerLevel.tick}
	 * 末尾（{@code @At("TAIL")}，{@code ServerLevel:432-456} 之后），与 R196 同序。
	 *
	 * <p>集合语义（{@code abw:52 protected Set G = new HashSet()} + {@code abw:3414-3432}）：每位玩家周围
	 * 半径 7 的 15x15 区块（{@code byte var5 = 7}），HashSet 去重；元素 {@code abp}
	 * （{@code abp.java:10-20}）的 {@code hashCode = x ^ z}。端口用 {@code HashSet<Long>}：
	 * {@code Long.hashCode} 同为 {@code x ^ z}，插入序列亦相同（玩家序、x 外层 z 内层、-7..7），
	 * 因此遍历序与 R196 一致。
	 */
	@Inject(
			method = "tick(Ljava/util/function/BooleanSupplier;)V",
			at = @At("TAIL"))
	private void mite$r196TickActivePlayerChunks(java.util.function.BooleanSupplier haveTime, CallbackInfo ci) {
		ServerLevel self = (ServerLevel) (Object) this;
		if (!mite$r196ChunkChainDimension(self) || self.getServer() == null) {
			return;
		}
		java.util.HashSet<Long> activeChunks = new java.util.HashSet<>();
		for (ServerPlayer player : self.players()) {
			int playerChunkX = Mth.floor(player.getX() / 16.0);
			int playerChunkZ = Mth.floor(player.getZ() / 16.0);
			for (int offsetX = -7; offsetX <= 7; offsetX++) {
				for (int offsetZ = -7; offsetZ <= 7; offsetZ++) {
					activeChunks.add(mite$r196ChunkKey(playerChunkX + offsetX, playerChunkZ + offsetZ));
				}
			}
		}
		// A-62：正常路径已由 <init> TAIL 复刻 canonical 构造期首抽（abw.java:193）。此处只保留
		// 「构造注入没跑到」时的兜底，避免 -1 直接进入 mood 判定（canonical 里 O 的合法值可以是 0）。
		if (this.mite$r196AmbientCountdown < 0) {
			this.mite$r196AmbientCountdown = self.getRandom().nextInt(12000);
		}
		if (this.mite$r196AmbientCountdown > 0) {
			this.mite$r196AmbientCountdown--;
		}
		for (long key : activeChunks) {
			int chunkX = (int) key;
			int chunkZ = (int) (key >>> 32);
			LevelChunk chunk = self.getChunkSource().getChunkNow(chunkX, chunkZ);
			if (chunk == null) {
				// A-61（BATCH 68）：canonical js.g():957 `this.e(var4.a, var4.b)` = abw.e:1046-1048
				// = jr.d:98-101 —— 未加载时**在服务端**走 `c(cx,cz)`（jr:62-95）＝「磁盘读档 / 缺档即生成」，
				// 从不跳过；只有 isRemote 或占位模式才返回空 chunk `this.c`。端口此前直接 `continue`，
				// 会把该 chunk 一整套 RNG 抽取（`js:963` nextInt(rarity)、`js:975` nextInt(16)、LCG 位序、
				// mood 倒计时）整体跳过 ⇒ 同世界后续随机序列整体位移（红线）。
				// 26.3 的等价入口是同步取块（缺块时主线程等待 chunk system 生成/读档完成），
				// 语义与 jr.d 的「返回真实 chunk」一致；`getChunkNow` 只是先避开无谓的同步开销。
				chunk = self.getChunk(chunkX, chunkZ);
			}
			this.mite$r196MoodSound(self, chunk, chunkX, chunkZ);
			com.mite.content.MitePendingSandFallOperations.perform(self, chunk);
			this.mite$r196ChunkChain(self, chunk);
		}
	}

	/** canonical {@code abp.a(int,int)}（{@code abp.java:10-12}）：键的低 32 位放 x、高 32 位放 z。 */
	@Unique
	private static long mite$r196ChunkKey(int x, int z) {
		return ((long) x & 0xFFFFFFFFL) | (((long) z & 0xFFFFFFFFL) << 32);
	}

	/**
	 * canonical {@code abw.a(int, int, adr)}（{@code abw.java:3448-3478}）= js:958 的洞穴环境音。
	 *
	 * <p>它是 chunk 链的一部分：{@code O == 0} 时才吃掉一次 LCG（{@code k = k*3+1013904223}），
	 * 因此是否抽、何时抽都是随机流合同；{@code O} 由 {@code abw:3436-3438} 每 tick 递减、
	 * 触发后重置为 {@code nextInt(12000) + 6000}（{@code abw:121-123}）。
	 */
	@Unique
	private void mite$r196MoodSound(ServerLevel self, LevelChunk chunk, int chunkX, int chunkZ) {
		if (this.mite$r196AmbientCountdown != 0) {
			return;
		}
		int packed = this.mite$nextLcg();
		int localX = packed & 15;
		int localZ = packed >> 8 & 15;
		int y = mite$r196MoodSoundY(self, packed >> 16 & 127);
		BlockPos pos = new BlockPos(chunkX * 16 + localX, y, chunkZ * 16 + localZ);
		if (!self.getBlockState(pos).isAir()) {
			return;
		}
		if (self.getLightEngine().getRawBrightness(pos, 0) > self.getRandom().nextInt(8)) {
			return;
		}
		// canonical {@code b(ach.a, ...)}（abw:1479-1500）读存档天空光；无天空光的维度（下界/地下世界）
		// 该值恒 0，直接短路避免触碰不存在的 skylight 引擎。
		if (self.dimensionType().hasSkyLight() && self.getBrightness(LightLayer.SKY, pos) > 0) {
			return;
		}
		double centerX = pos.getX() + 0.5;
		double centerY = pos.getY() + 0.5;
		double centerZ = pos.getZ() + 0.5;
		ServerPlayer closest = mite$r196ClosestPlayer(self, centerX, centerY, centerZ, 8.0);
		if (closest == null || closest.distanceToSqr(centerX, centerY, centerZ) <= 4.0) {
			return;
		}
		float pitch = 0.8F + self.getRandom().nextFloat() * 0.2F;
		self.getServer().getPlayerList().broadcastAll(new ClientboundSoundPacket(
				SoundEvents.AMBIENT_CAVE, SoundSource.AMBIENT, centerX, centerY, centerZ, 0.7F, pitch, 0L));
		this.mite$r196AmbientCountdown = self.getRandom().nextInt(12000) + 6000;
	}

	/**
	 * canonical 的 {@code y = k >> 16 & 127} 是**世界内绝对 y**（R196 所有世界 y 从 0 起，主世界/地下世界
	 * {@code S()=256}、下界 128），因此按「世界基岩同一偏移」映射：{@code level.getMinY() + canonicalY}。
	 * 26.3 主世界 {@code min_y=-64} ⇒ 减 64（与原实现一致）；下界与地下世界 {@code min_y=0} ⇒ 不偏移。
	 * LCG 抽数不受影响。
	 */
	@Unique
	private static int mite$r196MoodSoundY(ServerLevel level, int canonicalY) {
		return level.getMinY() + canonicalY;
	}

	/** canonical {@code abw.getClosestPlayer(x,y,z,dist,true)}（{@code abw.java:4927-4945}）：严格较小者胜。 */
	@Unique
	private static ServerPlayer mite$r196ClosestPlayer(ServerLevel level, double x, double y, double z,
			double maxDistance) {
		ServerPlayer best = null;
		double bestDistance = -1.0;
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator() || player.isDeadOrDying() || player.getHealth() <= 0.0F) {
				continue;
			}
			double distance = player.distanceToSqr(x, y, z);
			if ((maxDistance < 0.0 || distance < maxDistance * maxDistance)
					&& (bestDistance == -1.0 || distance < bestDistance)) {
				best = player;
				bestDistance = distance;
			}
		}
		return best;
	}

	/**
	 * canonical {@code js:962-1029} 的单 chunk 链：thunder（先抽 rarity 后判天气）→ iceandsnow（一次
	 * {@code nextInt(16)} + 一次 LCG 取列）→ tickTiles（每参与随机刻的 section 固定 3 次 LCG）→ 书签。
	 *
	 * <p>调用方已先行完成 js:958（环境音）与 js:961（待落沙）；js:960 {@code updateSkylight(false)}
	 * 的等效工作由 26.3 光照引擎承担。
	 */
	@Unique
	private void mite$r196ChunkChain(ServerLevel self, LevelChunk chunk) {
		ChunkPos chunkPos = chunk.getPos();
		int chunkMinX = chunkPos.getMinBlockX();
		int chunkMinZ = chunkPos.getMinBlockZ();

		// js:958（abw.a 环境音）与 js:961（待落沙）已由驱动循环在进入本方法前完成；js:960 updateSkylight
		// 的等效工作由 26.3 光照引擎承担。

		MiteLakeWorldAdapter world = new MiteLakeWorldAdapter(self);
		RandomSource random = self.getRandom();
		long worldTime = self.getOverworldClockTime();
		// abw.updateMoonFlags:6677-6699 只对主世界调用（非主世界直接 setErrorMessage 并保持字段默认 false），
		// 因此下界/地下世界的 isBloodMoon24HourPeriod() 恒 false ⇒ 雷击稀有度恒 100000。
		boolean overworld = self.dimension().equals(Level.OVERWORLD);
		boolean bloodMoon = overworld && MiteMoon.isBloodMoon(worldTime); // js:949 isBloodMoon24HourPeriod
		int rarityOfLightning = bloodMoon ? 20000 : 100000;           // js:950
		// abw.updateWeatherFlags:6663-6684 同样只对主世界调用：非主世界的 is_precipitating/is_storming 恒 false。
		boolean precipitating = overworld && self.isRaining();         // abw.isPrecipitating(true) = rainStrength > 0.2
		boolean thundering = overworld && self.isThundering();         // abw.isThundering(true)

		// ---- js:962-972 thunder：先抽 nextInt(rarity)，再判天气（抽取顺序是合同）----
		if (random.nextInt(rarityOfLightning) == 0 && precipitating && thundering) {
			int packed = this.mite$nextLcg();
			int x = chunkMinX + (packed & 15);
			int z = chunkMinZ + (packed >> 8 & 15);
			int y = MiteAiWorld.precipitationHeight(self, x, z);                            // js:967-968 this.h(x, z)

			if (mite$r196CanLightningStrikeAt(self, world, x, y, z, bloodMoon)) {
				LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(self, EntitySpawnReason.EVENT);

				if (bolt != null) {
					// js:970 this.c(new sp(this, x, y, z))：R196 无「仅视觉」概念、也无骷髅马陷阱。
					bolt.snapTo(Vec3.atBottomCenterOf(new BlockPos(x, y, z)));
					bolt.setVisualOnly(false);
					self.addFreshEntity(bolt);
				}
			}
		}

		// ---- js:974-998 iceandsnow：每 chunk 一次 nextInt(16)，再抽一次 LCG 定列 ----
		if (random.nextInt(16) == 0) {
			int packed = this.mite$nextLcg();
			int x = chunkMinX + (packed & 15);
			int z = chunkMinZ + (packed >> 8 & 15);
			int y = MiteAiWorld.precipitationHeight(self, x, z);

			// js:976-977：y(x, y-1, z) → setBlock(x, y-1, z, ICE)。
			if (MiteSurfaceSnow.canFreezeAtShore(self, world, x, y - 1, z)) {
				self.setBlock(new BlockPos(x, y - 1, z), Blocks.ICE.defaultBlockState(), 3);
			}

			// js:978-979：isPrecipitating && z(x, y, z) → placeSnowfallAt(x, y, z)。
			if (precipitating && MiteSurfaceSnow.canSnow(self, world, x, y, z)) {
				MiteTimeForwardingRuntime.placeSnowfallAt(self, x, y, z);
			}

			// js:980-995：生物群系门 canSpawnLightningBolt(bloodMoon) 之后对**下方方块**跑一次 aqz.g。
			if (precipitating) {
				BlockPos pos = new BlockPos(x, y, z);

				if (mite$r196CanSpawnLightningBolt(self.getBiome(pos).value(), bloodMoon)) {
					BlockPos below = new BlockPos(x, y - 1, z);

					if (!self.getBlockState(below).isAir()) {          // js:993 if (var13 != 0)
						mite$r196PrecipitationTick(self, below);
					}
				}
			}
		}

		// ---- js:1000-1023 tickTiles：每「参与随机刻」section 固定 3 次；LCG 抽数不受 gate 影响 ----
		boolean performRandomBlockTicks = MiteTimeForwardingRuntime.shouldTimeProgress(self) // js:145-151
				// A-122：uf.isGhost():2253-2260 只判用户名 "Dedicated_Server"（端口无此合成玩家）⇒ 任一在线玩家即满足。
				&& !self.getServer().getPlayerList().getPlayers().isEmpty();
		LevelChunkSection[] sections = chunk.getSections();

		for (int sectionIndex = 0; sectionIndex < sections.length; sectionIndex++) {
			LevelChunkSection section = sections[sectionIndex];

			if (section == null || !section.isRandomlyTicking()) {     // ads.b() = this.c > 0
				continue;
			}

			int sectionY = chunk.getSectionYFromSectionIndex(sectionIndex);
			int sectionMinY = SectionPos.sectionToBlockCoord(sectionY); // ads.d() = this.a

			for (int i = 0; i < 3; i++) {                             // js:1006 固定 3 次
				int packed = this.mite$nextLcg();
				int localX = packed & 15;
				int localZ = packed >> 8 & 15;
				int localY = packed >> 16 & 15;
				BlockState state = section.getBlockState(localX, localY, localZ);

				if (!state.isRandomlyTicking()) {                      // aqz.s() = needsRandomTick
					continue;
				}

				if (!performRandomBlockTicks) {
					continue;
				}

				BlockPos pos = new BlockPos(chunkMinX + localX, sectionMinY + localY, chunkMinZ + localZ);

				if (state.is(Blocks.SNOW_BLOCK)) {
					// canonical aqm.updateTick 的融化支（雪方块 → 7 层雪），见 MiteTimeForwardingRuntime。
					MiteTimeForwardingRuntime.applySnowBlockMelt(self, pos.getX(), pos.getY(), pos.getZ());
				} else {
					state.randomTick(self, pos, random);               // aqz.updateTick
				}
			}
		}

		// js:1025-1029：区块时间书签（原挂在 tickChunk TAIL，此处在链末显式调用，等价且不再受 cancel 影响）。
		com.mite.content.MiteChunkTimeForwarding.onChunkTicked(chunk, self.getGameTime());
	}

	/**
	 * canonical {@code abw.java:5317-5332 F(x, y, z)}（雷击目标门）。
	 *
	 * <p>{@code isPrecipitating(true)} → {@code canBlockSeeTheSky} → {@code h(x,z) <= y} → 生物群系
	 * {@code c()}(=S) 与 {@code canSpawnLightningBolt(bloodMoon)}。
	 */
	@Unique
	private static boolean mite$r196CanLightningStrikeAt(ServerLevel level, MiteLakeWorldAdapter world,
			int x, int y, int z, boolean bloodMoon) {
		if (!level.isRaining()) {                                     // abw:5318
			return false;
		}

		BlockPos pos = new BlockPos(x, y, z);

		if (!level.canSeeSky(pos)) {                                  // abw:5322 l() = adr.canBlockSeeTheSky
			return false;
		}

		if (MiteAiWorld.precipitationHeight(level, x, z) > y) {          // abw:5326 h() = adr.d(), not surface height
			return false;
		}

		Biome biome = level.getBiome(pos).value();

		if (mite$r196SnowyLightningBan(biome)) {                      // acq:169-171 c() = S
			return false;
		}

		return mite$r196CanSpawnLightningBolt(biome, bloodMoon);
	}

	/**
	 * canonical {@code acq.java:169-171 c() = this.S}：R196 在 Ice Plains / Ice Mountains / Taiga / TaigaHills /
	 * FrozenOcean / FrozenRiver 上用 {@code .b()} 置 {@code S = true}（禁雷、禁降水落锅）。
	 *
	 * <p>实证映射：这些群系全部是寒带 ⇒ 26.3 判据用 {@code getBaseTemperature() <= 0.15F}，
	 * 与 canonical {@code acq.isFreezing()}（acq:247-249）同阈值。
	 */
	@Unique
	private static boolean mite$r196SnowyLightningBan(Biome biome) {
		return biome.getBaseTemperature() <= 0.15F;
	}

	/**
	 * canonical {@code acq.java:173-175 canSpawnLightningBolt(boolean)} = {@code S ? false : (T || bloodMoon)}。
	 *
	 * <p>{@code T}（允许降雨）在 R196 由 {@code .m()} 关掉：Desert / DesertHills / Hell / Sky / Underworld
	 * ⇒ 26.3 判据 {@code biome.hasPrecipitation()}（同组群系全为 NONE）。
	 */
	@Unique
	private static boolean mite$r196CanSpawnLightningBolt(Biome biome, boolean bloodMoon) {
		if (mite$r196SnowyLightningBan(biome)) {
			return false;
		}

		return biome.hasPrecipitation() || bloodMoon;
	}

	/**
	 * canonical {@code aqz.java:1783-1784 g(world, x, y, z)} 的默认空实现；全库唯一覆写是
	 * {@code anj.java:169-176}（坩埚：{@code if (world.s.nextInt(20) == 1)} 且水位 {@code < 3} 则加一层）。
	 *
	 * <p>RNG 顺序：**先抽** {@code nextInt(20)} 再读水位（抽数不看水位，是合同）。
	 */
	@Unique
	private static void mite$r196PrecipitationTick(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);

		if (!state.is(Blocks.CAULDRON) && !state.is(Blocks.WATER_CAULDRON)) {
			return;
		}

		// R196 anj.g: every cauldron consumes the draw, including empty/full ones.
		if (level.getRandom().nextInt(20) == 1) {
			int fill = state.is(Blocks.CAULDRON) ? 0 : state.getValue(LayeredCauldronBlock.LEVEL);

			if (fill < LayeredCauldronBlock.MAX_FILL_LEVEL) {
				level.setBlock(pos, Blocks.WATER_CAULDRON.defaultBlockState()
						.setValue(LayeredCauldronBlock.LEVEL, fill + 1), 2);
			}
		}
	}
}
