package com.mite.content;

import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.phys.AABB;

/** si:5-10 / nn:185-199,223-240: separate constructor and current O/P, without size-change movement. */
public final class W08R196DragonPart extends EnderDragonPart {
	private EntityDimensions mite$dimensions;

	public W08R196DragonPart(EnderDragon dragon, String name, float width, float height) {
		super(dragon, name, width, height);
		// nn starts at (0,0,0) with width .6F. a(width,height) changes max, not its minimum.
		float halfInitialWidth = 0.6F / 2.0F;
		setBoundingBox(new AABB(-halfInitialWidth, 0.0, -halfInitialWidth,
				-halfInitialWidth + (double) width, height, -halfInitialWidth + (double) width));
	}

	/** sk:213-222 assigns O/P directly; do not call refreshDimensions/fudgePositionAfterSizeChange. */
	@SuppressWarnings("deprecation")
	public void mite$setPartSize(float width, float height) {
		mite$dimensions = EntityDimensions.scalable(width, height);
		fixupDimensions();
	}

	@Override
	public EntityDimensions getDimensions(Pose pose) {
		// EnderDragonPart's constructor calls refreshDimensions before our dimensions are assigned.
		return mite$dimensions == null ? super.getDimensions(pose) : mite$dimensions;
	}

	/** nn:1518-1524: old/current render coordinates are set to the same new part position. */
	public void mite$place(double x, double y, double z) {
		setPos(x, y, z);
		setYRot(0.0F);
		setXRot(0.0F);
		mite$finishPartPosition();
	}

	public void mite$finishPartPosition() {
		xo = xOld = getX();
		yo = yOld = getY();
		zo = zOld = getZ();
		yRotO = xRotO = 0.0F;
	}
}
