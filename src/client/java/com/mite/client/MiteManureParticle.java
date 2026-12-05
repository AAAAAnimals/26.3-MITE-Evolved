package com.mite.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/**
 * canonical {@code beq:4-31}（extends {@code beg}）的 manure 粒子：纹理 98、最终色 {@code bfl:2425-2428} 覆盖 0.4/0.3/0.2、
 * 包围盒 0.02、渲染半尺寸 {@code 0.1F*h}（h 基准 = 表值+1.0F，再乘 {@code rand*0.6F+0.5F}）、
 * 速度 {@code *0.02}、寿命 {@code (int)(20.0/(表值*0.8+0.2))}、每 tick 移动后 {@code *0.99} 衰减。
 *
 * <p><b>未完成/近似</b>：{@code RNG.float_1} 表初始化、{@code beg} 实例索引与 {@code beq} 静态索引两条序列、
 * {@code beg:49-56} 原速度公式与 float 模长未逐项复现（现用粒子自身 {@code random} 近似，且现代父类速度初始化额外执行）；
 * 纹理 98 → 资源精灵为近似映射；实际渲染/显示待游戏验证。
 */
public class MiteManureParticle extends SingleQuadParticle {
	private MiteManureParticle(ClientLevel level, double x, double y, double z,
			double xd, double yd, double zd, TextureAtlasSprite sprite) {
		super(level, x, y, z, xd, yd, zd, sprite);
		// canonical beg:42：h 基准 = 表值 + 1.0F（现代用 random 近似 RNG.float_1 表）。
		float hBase = this.random.nextFloat() + 1.0F;
		// canonical beq:6-8：先写随机灰（保留构造抽样/顺序；随后由 bfl 覆盖）。
		float shade = this.random.nextFloat() * 0.1F + 0.2F;
		this.rCol = shade;
		this.gCol = shade;
		this.bCol = shade;
		// canonical beq:11 a(0.02F,0.02F)：包围盒 0.02（现代 Particle.setSize(w,h) 适配；与渲染 quadSize 分开）。
		this.setSize(0.02F, 0.02F);
		// canonical beq:12 + beg:128：h = hBase * (rand*0.6F+0.5F)；渲染半尺寸 0.1F*h（**不是** 0.02）。
		float h = hBase * (this.random.nextFloat() * 0.6F + 0.5F);
		this.quadSize = 0.1F * h;
		// canonical beq:13-15：速度 *0.02。
		this.xd *= 0.02F;
		this.yd *= 0.02F;
		this.zd *= 0.02F;
		// canonical beq:16：寿命 (int)(20.0/(表值*0.8+0.2))——表值为 float，0.8/0.2 为 double，故提升为 double。
		this.lifetime = (int) (20.0 / (this.random.nextFloat() * 0.8 + 0.2));
		this.hasPhysics = false; // canonical beq:16 this.Z = true（无碰撞）
		// canonical bfl:2425-2428 → beg.b:72-76：最终**覆盖** RGB 为棕 0.4F/0.3F/0.2F。
		this.rCol = 0.4F;
		this.gCol = 0.3F;
		this.bCol = 0.2F;
	}

	/** 工厂入口（供 {@code ParticleProvider} 调用）。 */
	public static MiteManureParticle create(ClientLevel level, double x, double y, double z,
			double xd, double yd, double zd, TextureAtlasSprite sprite) {
		return new MiteManureParticle(level, x, y, z, xd, yd, zd, sprite);
	}

	@Override
	public void tick() {
		// canonical beq:20-30（覆盖 tick，不调用 super 以免双移动/双计龄）。
		this.xo = this.x;
		this.yo = this.y;
		this.zo = this.z;
		this.move(this.xd, this.yd, this.zd);
		this.xd *= 0.99;
		this.yd *= 0.99;
		this.zd *= 0.99;
		if (++this.age > this.lifetime) {
			this.remove();
		}
	}

	@Override
	protected SingleQuadParticle.Layer getLayer() {
		return SingleQuadParticle.Layer.OPAQUE;
	}
}
