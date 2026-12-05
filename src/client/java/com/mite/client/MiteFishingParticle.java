package com.mite.client;

import com.mite.content.MiteBlockProperties;
import com.mite.content.MiteFishingBite;
import com.mite.content.MiteMaterialContract;
import com.mite.content.MiteParticleRng;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.phys.AABB;

/** beg + bdp bubble, or bet -> beo splash; no steam, smoke, modern bubble or modern splash provider. */
public final class MiteFishingParticle extends SingleQuadParticle {
    private static final Layer SHEET = new Layer(false,
            Identifier.fromNamespaceAndPath("mite", "textures/particle/r196_fishing.png"), RenderPipelines.OPAQUE_PARTICLE);
    private final boolean bubble;
    private final float collisionSize;
    private final int textureIndex;
    private int remaining;
    private boolean previousPositionInitialized;

    private MiteFishingParticle(ClientLevel level, boolean bubble, double x, double y, double z,
            double vx, double vy, double vz) {
        super(level, x, y, z, null);
        this.bubble = bubble;
        // nn:104 owns a Random, beg:27 consumes exactly its first nextInt for RNG.float_1 indexing.
        Random canonicalRandom = new Random();
        int index = canonicalRandom.nextInt();
        float unusedU = MiteParticleRng.floatAt(++index) * 3.0F;
        float unusedV = MiteParticleRng.floatAt(++index) * 3.0F;
        float size = MiteParticleRng.floatAt(++index) + 1.0F;
        int unusedLifetime = (int) (4.0F / (MiteParticleRng.floatAt(++index) * 0.9F + 0.1F));
        this.xd = (bubble ? vx : 0.0) + MiteParticleRng.floatAt(++index) * 0.8F - 0.4F;
        this.yd = (bubble ? vy : 0.0) + MiteParticleRng.floatAt(++index) * 0.8F - 0.4F;
        this.zd = (bubble ? vz : 0.0) + MiteParticleRng.floatAt(++index) * 0.8F - 0.4F;
        float speed = (MiteParticleRng.floatAt(++index) * (float) Math.random() + 1.0F) * 0.15F;
        float length = (float) Math.sqrt(this.xd * this.xd + this.yd * this.yd + this.zd * this.zd);
        this.xd = this.xd / length * speed * 0.4F;
        this.yd = this.yd / length * speed * 0.4F + 0.1F;
        this.zd = this.zd / length * speed * 0.4F;
        if (bubble) {
            this.textureIndex = 32;
            this.collisionSize = 0.02F;
            size = size * (canonicalRandom.nextFloat() * 0.6F + 0.2F);
            this.xd = vx * 0.2F + (float) (Math.random() * 2.0 - 1.0) * 0.02F;
            this.yd = vy * 0.2F + (float) (Math.random() * 2.0 - 1.0) * 0.02F;
            this.zd = vz * 0.2F + (float) (Math.random() * 2.0 - 1.0) * 0.02F;
            this.remaining = (int) (8.0 / (Math.random() * 0.8 + 0.2));
        } else {
            this.xd *= 0.3F;
            this.yd = (float) Math.random() * 0.2F + 0.1F;
            this.zd *= 0.3F;
            this.textureIndex = 19 + canonicalRandom.nextInt(4) + 1; // bet.i then beo.h (increment U).
            this.collisionSize = 0.01F;
            this.remaining = (int) (8.0 / (Math.random() * 0.8 + 0.2));
            if (vy == 0.0 && (vx != 0.0 || vz != 0.0)) {
                this.xd = vx; this.yd = vy + 0.1; this.zd = vz;
            }
        }
        this.rCol = this.gCol = this.bCol = 1.0F;
        this.quadSize = 0.1F * size;
        this.hasPhysics = true;
        this.setSize(this.collisionSize, this.collisionSize);
        // beg:34 retains N=0.1F after bdp/bet change the dimensions; do not use size/2 as the yOffset.
        this.setBoundingBox(this.getBoundingBox().move(0.0, -(double) (0.2F / 2.0F), 0.0));
    }

    public static MiteFishingParticle create(ClientLevel level, boolean bubble, double x, double y, double z,
            double vx, double vy, double vz) {
        return new MiteFishingParticle(level, bubble, x, y, z, vx, vy, vz);
    }

    @Override public void tick() {
        this.xo = this.x; this.yo = this.y; this.zo = this.z;
        if (this.bubble) {
            this.yd += 0.002;
            this.move(this.xd, this.yd, this.zd);
            this.xd *= 0.85F; this.yd *= 0.85F; this.zd *= 0.85F;
            if (!this.level.getBlockState(BlockPos.containing(this.x, this.y, this.z)).is(Blocks.WATER)) this.remove();
            if (this.remaining-- <= 0) this.remove();
            return;
        }
        this.yd = this.yd - 0.04F; // beo changes bet's 0.06F gravity to 0.04F.
        this.move(this.xd, this.yd, this.zd);
        this.xd *= 0.98F; this.yd *= 0.98F; this.zd *= 0.98F;
        if (this.remaining-- <= 0) this.remove();
        if (this.onGround) {
            if (Math.random() < 0.5) this.remove();
            this.xd *= 0.7F; this.zd *= 0.7F;
        }
        if (!(this.yd > 0.0)) {
            BlockPos pos = BlockPos.containing(this.x, this.y, this.z);
            if (Mth.floor(this.y + this.yd) < MiteFishingBite.precipitationHeight(this.level, pos.getX(), pos.getZ()) - 1) {
                this.remove();
            } else {
                var state = this.level.getBlockState(pos);
                if (!state.isAir()) {
                    var material = MiteMaterialContract.classify(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
                    if (material.isSolid()) {
                        if (MiteBlockProperties.standardFormCube(state)) this.remove();
                        else {
                            var shape = state.getShape(this.level, pos);
                            // bet:55 literally compares world y with LOCAL block.cQ; preserve that boundary.
                            if (!shape.isEmpty() && this.y < shape.max(net.minecraft.core.Direction.Axis.Y)) this.remove();
                        }
                    } else if (state.is(Blocks.WATER) || state.is(Blocks.LAVA)) {
                        int meta = state.getValue(LiquidBlock.LEVEL);
                        if (meta >= 8) meta = 0;
                        double top = pos.getY() + 1 - (meta + 1) / 9.0F; // apc.d:51-56
                        if (this.y + this.yd < top) this.remove();
                    }
                }
            }
        }
    }

    @Override public void move(double dx, double dy, double dz) {
        AABB box = this.getBoundingBox(), swept = box.expandTowards(dx, dy, dz);
        List<AABB> obstacles = new ArrayList<>();
        for (var shape : this.level.getBlockCollisions(null, swept))
            for (var obstacle : shape.toAabbs()) if (obstacle.intersects(swept)) obstacles.add(obstacle);
        // abw.a includes collision boxes from boats, not ordinary living entity bounding boxes.
        for (var entity : this.level.getEntities((net.minecraft.world.entity.Entity) null, swept.inflate(0.25)))
            if (entity instanceof net.minecraft.world.entity.vehicle.boat.AbstractBoat && entity.getBoundingBox().intersects(swept))
                obstacles.add(entity.getBoundingBox());
        double originalX = dx, originalY = dy, originalZ = dz;
        AxisMove yMove = clip(box, obstacles, 1, dy, this.collisionSize); dy = yMove.delta(); box = yMove.box();
        AxisMove xMove = clip(box, obstacles, 0, dx, this.collisionSize); dx = xMove.delta(); box = xMove.box();
        AxisMove zMove = clip(box, obstacles, 2, dz, this.collisionSize); dz = zMove.delta(); box = zMove.box();
        this.setBoundingBox(box);
        this.x = (box.minX + box.maxX) / 2.0;
        this.y = box.minY + (double) (0.2F / 2.0F);
        this.z = (box.minZ + box.maxZ) / 2.0;
        this.onGround = originalY != dy && originalY < 0.0;
        if (originalX != dx) this.xd = 0.0;
        if (originalY != dy) this.yd = 0.0;
        if (originalZ != dz) this.zd = 0.0;
    }
    private record AxisMove(AABB box, double delta) { }
    private static AxisMove clip(AABB moving, List<AABB> obstacles, int axis, double delta, float extent) {
        double[] min = {moving.minX, moving.minY, moving.minZ}, max = {moving.maxX, moving.maxY, moving.maxZ};
        double positive = Double.NaN, negative = Double.NaN;
        int first = axis == 0 ? 1 : 0, second = axis == 2 ? 1 : 2;
        for (AABB box : obstacles) {
            double[] otherMin = {box.minX, box.minY, box.minZ}, otherMax = {box.maxX, box.maxY, box.maxZ};
            if (!(max[first] > otherMin[first]) || !(min[first] < otherMax[first])
                    || !(max[second] > otherMin[second]) || !(min[second] < otherMax[second])) continue;
            if (delta > 0.0 && max[axis] <= otherMin[axis]) {
                if (Double.isNaN(positive) || positive > otherMin[axis]) positive = otherMin[axis];
                double gap = otherMin[axis] - max[axis]; if (gap < delta) delta = gap;
            }
            if (delta < 0.0 && min[axis] >= otherMax[axis]) {
                if (Double.isNaN(negative) || negative < otherMax[axis]) negative = otherMax[axis];
                double gap = otherMax[axis] - min[axis]; if (gap > delta) delta = gap;
            }
        }
        if (!Double.isNaN(positive)) { max[axis] = positive; min[axis] = positive - extent; }
        else if (!Double.isNaN(negative)) { min[axis] = negative; max[axis] = negative + extent; }
        else { min[axis] += delta; max[axis] += delta; }
        return new AxisMove(new AABB(min[0], min[1], min[2], max[0], max[1], max[2]), delta);
    }

    @Override protected void extractRotatedQuad(net.minecraft.client.renderer.state.level.QuadParticleRenderState state,
            net.minecraft.client.Camera camera, org.joml.Quaternionf rotation, float partialTicks) {
        if (!this.previousPositionInitialized) {
            this.xo = this.x; this.yo = this.y; this.zo = this.z; this.previousPositionInitialized = true;
        }
        var cameraPos = camera.position();
        float x = (float) (this.x * partialTicks + this.xo * (1.0 - partialTicks) - cameraPos.x());
        float y = (float) (this.y * partialTicks + this.yo * (1.0 - partialTicks) - cameraPos.y());
        float z = (float) (this.z * partialTicks + this.zo * (1.0 - partialTicks) - cameraPos.z());
        this.extractRotatedQuad(state, rotation, x, y, z, partialTicks);
    }
    @Override protected Layer getLayer() { return SHEET; }
    @Override protected float getU0() { return (this.textureIndex % 16) / 16.0F; }
    @Override protected float getU1() { return this.getU0() + 0.0624375F; }
    @Override protected float getV0() { return (this.textureIndex / 16) / 16.0F; }
    @Override protected float getV1() { return this.getV0() + 0.0624375F; }
}
