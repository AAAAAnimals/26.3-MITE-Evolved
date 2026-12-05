package com.mite.client;

import com.mite.content.MiteParticleRng;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.RandomSource;

/**
 * canonical {@code EntitySacredFX} 的端口（{@code bfl:2433-2434}：{@code EnumParticle.sacred} →
 * {@code new EntitySacredFX(world, x, y, z)}，唯一生产点 {@code ant.java:117-129} = 枯萎木随机显示 tick）。
 *
 * <p>逐项对应：
 * <ul>
 *   <li>静态 255 项运动表 {@code EntitySacredFX:96-123}：局部索引 1..765 读 {@code RNG.float_1}，
 *       每项两次 {@code Math.random()} 定尺度，{@code ls.a} 取模长（1.6.4 {@code MathHelper.sqrt_double} 返回
 *       <b>float</b>，故端口 {@code (float) Math.sqrt(...)}），随后 {@code *0.4F}（y 另 {@code +0.1F}）、
 *       {@code *0.1F} 与「模长平方 > 1.0E-5F 时逐次 {@code *0.8F}」的收敛循环；</li>
 *   <li>构造 {@code :13-32}：{@code x/y/z}(=beg 的<b>运动</b>) 取运动表下一项并循环自增；tint
 *       {@code (1.0F, 1.0F, 0.9F)}、alpha {@code 0.15F}；{@code h *= 0.25F; h *= par8}（{@code par8}=1.0F）后存
 *       {@code reddustParticleScale}；寿命 {@code 60 + RNG.int_32[++random_number_index & 32767]}；
 *       {@code Z = false}（= 参与碰撞；与 {@code beq:16 Z = true ⇒ hasPhysics = false} 反向约定一致）；</li>
 *   <li>{@code c(float) :35-49}（亮度）= 天空光固定 {@code 240}、方块光沿用父类；</li>
 *   <li>{@code a(...) :56-69}（渲染）{@code h = reddustParticleScale * clamp(((f+par2)/g)*32, 0, 1)}，
 *       渲染半尺寸 {@code 0.1F*h} ⇒ 端口 {@link #getQuadSize(float)}；</li>
 *   <li>{@code l_() :71-94}（tick，完全覆盖、不调 super）：先 {@code prev = pos}，{@code f++ >= g} 即移除；
 *       {@code aw = (g-f)/g * 0.1F}；按运动移动；**竖直无位移时**水平运动 {@code *1.1}（double 字面量）；
 *       三轴 {@code *0.96F}；落地（{@code F}, {@code nn:1794 "OnGround"}）时水平 {@code *0.7F}。</li>
 * </ul>
 *
 * <p><b>登记（不近似、如实标注）</b>：
 * <ol>
 *   <li><b>精灵</b>：canonical {@code EntitySacredFX:31 this.i(100)} = 1.6.4 粒子图集单元
 *       {@code (b=100%16=4, c=100/16=6)}。端口资源 {@code assets/mite/textures/particle/sacred.png} =
 *       **从 R196 原包** {@code MITE Resource Pack 1.6.4.zip:assets/minecraft/textures/particle/particles.png}
 *       的该单元裁出的 8×8 原字节（非自造占位）。</li>
 *   <li><b>表读回退（多人）</b>：R196 的表在 {@code abw} 构造期以存档种子初始化（{@code RNG.init}）。端口在
 *       **单机**进世界时绑定同一种子；**多人无世界种子 ⇒ 不绑**（{@code MiteParticleRng.isInitialized()} 为假），
 *       此时表读改走本粒子自身的 {@code RandomSource}（表值在 R196 本为均匀分布 ⇒ 分布等价、序列不同）。
 *       绑定见 {@code MiteModClient}；缺口登记 {@code tasks/b-roll11-open-forensics.md} §3。</li>
 *   <li><b>{@code beg:27} 实例索引</b> = per-entity {@code new Random().nextInt()}（现代 {@code Particle.random}
 *       同为 per-particle {@code RandomSource.create()}）⇒ 端口按同一形态取索引并顺序消费 4 次表读
 *       （{@code d}/{@code e} 仅旧渲染路径用，保留消费顺序；{@code h} 参与渲染尺度；{@code g} 随后被覆盖）。</li>
 *   <li><b>{@code d(float)}（{@code :52-54} 返回 1.0F）</b>无现代等价（不影响运动/尺寸/颜色），不移植。</li>
 * </ol>
 *
 * <p><b>未游戏验证</b>（渲染项，登记夜窗目视）。
 */
public class MiteSacredParticle extends SingleQuadParticle {
	/** canonical {@code EntitySacredFX:3 random_motion_table_entries = 255}。 */
	private static final int RANDOM_MOTION_TABLE_ENTRIES = 255;
	/** canonical {@code EntitySacredFX:4-6}。 */
	private static final double[] RANDOM_MOTION_X = new double[RANDOM_MOTION_TABLE_ENTRIES];
	private static final double[] RANDOM_MOTION_Y = new double[RANDOM_MOTION_TABLE_ENTRIES];
	private static final double[] RANDOM_MOTION_Z = new double[RANDOM_MOTION_TABLE_ENTRIES];
	/** canonical {@code EntitySacredFX:7 next_random_motion_index}。 */
	private static int nextRandomMotionIndex;

	/** canonical {@code EntitySacredFX:96-123} 静态块（建表；建表期与 R196 同为类加载时刻）。 */
	static {
		RandomSource fallback = RandomSource.create();
		int randomNumberIndex = 0;

		for (int i = 0; i < RANDOM_MOTION_TABLE_ENTRIES; i++) {
			randomNumberIndex++;
			double motionX = tableFloat(randomNumberIndex, fallback) * 0.8F - 0.4F;
			randomNumberIndex++;
			double motionY = tableFloat(randomNumberIndex, fallback) * 0.8F - 0.4F;
			randomNumberIndex++;
			double motionZ = tableFloat(randomNumberIndex, fallback) * 0.8F - 0.4F;
			float var14 = (float) (Math.random() + Math.random() + 1.0) * 0.15F;
			float var15 = (float) Math.sqrt(motionX * motionX + motionY * motionY + motionZ * motionZ);
			motionX = motionX / var15 * var14 * 0.4F;
			motionY = motionY / var15 * var14 * 0.4F + 0.1F;
			motionZ = motionZ / var15 * var14 * 0.4F;
			motionX *= 0.1F;
			motionY *= 0.1F;

			for (motionZ *= 0.1F; motionX * motionX + motionY * motionY + motionZ * motionZ > 1.0E-5F;
					motionZ *= 0.8F) {
				motionX *= 0.8F;
				motionY *= 0.8F;
			}

			RANDOM_MOTION_X[i] = motionX;
			RANDOM_MOTION_Y[i] = motionY;
			RANDOM_MOTION_Z[i] = motionZ;
		}
	}

	/** canonical {@code EntitySacredFX:2 reddustParticleScale}。 */
	private final float reddustParticleScale;

	private MiteSacredParticle(ClientLevel level, double x, double y, double z, float scale, TextureAtlasSprite sprite) {
		super(level, x, y, z, 0.0, 0.0, 0.0, sprite);
		// canonical beg:27-45：实例索引 = per-entity `new Random().nextInt()`，顺序四次表读（d、e、h、g）。
		int instanceIndex = this.random.nextInt();
		tableFloat(++instanceIndex, this.random);
		tableFloat(++instanceIndex, this.random);
		float h = tableFloat(++instanceIndex, this.random) + 1.0F;
		tableFloat(++instanceIndex, this.random);
		// canonical EntitySacredFX:15-20：运动取运动表当前项（位置保持传入坐标）。
		this.xd = RANDOM_MOTION_X[nextRandomMotionIndex];
		this.yd = RANDOM_MOTION_Y[nextRandomMotionIndex];
		this.zd = RANDOM_MOTION_Z[nextRandomMotionIndex];

		if (++nextRandomMotionIndex >= RANDOM_MOTION_TABLE_ENTRIES) {
			nextRandomMotionIndex = 0;
		}

		// canonical EntitySacredFX:22-24：tint (1.0, 1.0, 0.9)、alpha 0.15。
		this.setColor(1.0F, 1.0F, 0.9F);
		this.setAlpha(0.15F);
		// canonical EntitySacredFX:26-28：h *= 0.25F; h *= par8; reddustParticleScale = h。
		h *= 0.25F;
		h *= scale;
		this.reddustParticleScale = h;
		this.quadSize = 0.1F * this.reddustParticleScale;
		// canonical EntitySacredFX:29：寿命 60 + RNG.int_32[++random_number_index & 32767]。
		this.lifetime = 60 + (MiteParticleRng.isInitialized()
				? MiteParticleRng.nextInt32()
				: this.random.nextInt() & 31);
		// canonical EntitySacredFX:30 this.Z = false（参与碰撞；见 beq:16 反向约定）。
		this.hasPhysics = true;
	}

	/** 工厂入口（供 {@code ParticleProvider} 调用）。 */
	public static MiteSacredParticle create(ClientLevel level, double x, double y, double z, float scale,
			TextureAtlasSprite sprite) {
		return new MiteSacredParticle(level, x, y, z, scale, sprite);
	}

	/**
	 * canonical {@code RNG.float_1[index & 32767]}。
	 *
	 * <p>表未初始化（多人无世界种子）⇒ 用 {@code fallback}（R196 表值为均匀分布 ⇒ 分布等价，登记偏差）。
	 */
	private static float tableFloat(int index, RandomSource fallback) {
		if (MiteParticleRng.isInitialized()) {
			return MiteParticleRng.floatAt(index);
		}

		return fallback.nextFloat();
	}

	@Override
	public void tick() {
		// canonical EntitySacredFX.l_:72-94（完全覆盖；R196 该 tick 不含重力/摩擦，故不调 super）。
		this.xo = this.x;
		this.yo = this.y;
		this.zo = this.z;

		if (this.age++ >= this.lifetime) {
			this.remove();
		}

		// canonical :80：aw = (g - f) / g * 0.1F。
		this.setAlpha((float) (this.lifetime - this.age) / this.lifetime * 0.1F);
		// canonical :81：按运动移动（x/y/z 在 beg 语义下即运动）。
		this.move(this.xd, this.yd, this.zd);

		// canonical :82-85：竖直无位移（v == s）⇒ 水平运动 *1.1（double 字面量）。
		if (this.y == this.yo) {
			this.xd *= 1.1;
			this.zd *= 1.1;
		}

		// canonical :87-89：三轴 *0.96F。
		this.xd *= 0.96F;
		this.yd *= 0.96F;
		this.zd *= 0.96F;

		// canonical :90-93：落地（nn:1794 "OnGround"）⇒ 水平 *0.7F。
		if (this.onGround) {
			this.xd *= 0.7F;
			this.zd *= 0.7F;
		}
	}

	@Override
	public float getQuadSize(float partialTick) {
		// canonical EntitySacredFX.a:56-69：h = reddustParticleScale * clamp(((f+par2)/g)*32, 0, 1)；半尺寸 0.1F*h。
		float var8 = (this.age + partialTick) / this.lifetime * 32.0F;

		if (var8 < 0.0F) {
			var8 = 0.0F;
		}

		if (var8 > 1.0F) {
			var8 = 1.0F;
		}

		return 0.1F * (this.reddustParticleScale * var8);
	}

	@Override
	protected int getLightCoords(float partialTick) {
		// canonical EntitySacredFX.c:35-49：240 | (方块光 << 16)（天空光固定满值）。
		int var3 = super.getLightCoords(partialTick);
		int var5 = var3 >> 16 & 0xFF;

		return 240 | var5 << 16;
	}

	@Override
	protected SingleQuadParticle.Layer getLayer() {
		// canonical aw（alpha）参与混合 ⇒ 半透明层。
		return SingleQuadParticle.Layer.TRANSLUCENT;
	}
}
