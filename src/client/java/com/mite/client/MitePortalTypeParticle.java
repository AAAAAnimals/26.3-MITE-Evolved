package com.mite.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.PortalParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/**
 * 2026-11-11 user directive: portal particles use the modern 26.3 {@link PortalParticle}
 * (motion, size curve, opaque layer, glow brightening) and keep only the R196 colours
 * (canonical bej:18-33: type 0 underworld, 1 runegate, 2 nether).
 */
public class MitePortalTypeParticle extends PortalParticle {
	public static final int TYPE_UNDERWORLD = 0;
	public static final int TYPE_RUNEGATE = 1;
	public static final int TYPE_NETHER = 2;

	private MitePortalTypeParticle(ClientLevel level, double x, double y, double z,
			double xd, double yd, double zd, int type, TextureAtlasSprite sprite) {
		super(level, x, y, z, xd, yd, zd, sprite);
		float tint = this.random.nextFloat() * 0.6F + 0.4F;
		if (type == TYPE_RUNEGATE) {
			tint = (tint + 1.0F) * 0.5F;
			this.rCol = 0.03137255F * tint;
			this.gCol = 0.4745098F * tint;
			this.bCol = 0.6F * tint;
		} else if (type == TYPE_NETHER) {
			this.rCol = 0.74509805F * tint;
			this.gCol = 0.14509805F * tint;
			this.bCol = 0.043137256F * tint;
		} else {
			this.rCol = 0.9F * tint;
			this.gCol = 0.3F * tint;
			this.bCol = tint;
		}
	}

	public static MitePortalTypeParticle create(int type, ClientLevel level, double x, double y, double z,
			double xd, double yd, double zd, TextureAtlasSprite sprite) {
		return new MitePortalTypeParticle(level, x, y, z, xd, yd, zd, type, sprite);
	}
}