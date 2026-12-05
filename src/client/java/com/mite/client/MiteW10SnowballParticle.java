package com.mite.client;

import com.mite.content.MiteParticleRng;
import java.util.Random;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** R196 beg + bdu/bel; only used by the explicit snowball FX sink. */
public final class MiteW10SnowballParticle extends SingleQuadParticle {
    private static final Layer R196_SHEET = new Layer(false,
            Identifier.fromNamespaceAndPath("mite", "textures/particle/particles.png"), RenderPipelines.OPAQUE_PARTICLE);
    private final boolean smoke;
    /** bel var14: EnumParticle.smoke passes 1.0F, EnumParticle.largesmoke passes 2.5F (bfl.java:2345/2384). */
    private final float smokeScale;
    private final float canonicalSize;
    private int textureIndex;

    private MiteW10SnowballParticle(ClientLevel level, double x, double y, double z,
            double dx, double dy, double dz, boolean smoke, float smokeScale) {
        // The host constructor's private particle RNG is not a canonical source. No host velocity constructor is used.
        super(level, x, y, z, null);
        this.smoke = smoke;
        this.smokeScale = smokeScale;
        // nn:104 allocates one Random per entity; beg:27 consumes its first nextInt for its private table index.
        // This is not a world, packet-handler, or global Random.
        Random canonicalRandom = new Random();
        int index = canonicalRandom.nextInt();
        float unusedU = MiteParticleRng.floatAt(++index) * 3.0F;
        float unusedV = MiteParticleRng.floatAt(++index) * 3.0F;
        float size = MiteParticleRng.floatAt(++index) + 1.0F;
        this.lifetime = (int) (4.0F / (MiteParticleRng.floatAt(++index) * 0.9F + 0.1F));
        this.age = 0;
        this.xd = (smoke ? 0.0 : dx) + MiteParticleRng.floatAt(++index) * 0.8F - 0.4F;
        this.yd = (smoke ? 0.0 : dy) + MiteParticleRng.floatAt(++index) * 0.8F - 0.4F;
        this.zd = (smoke ? 0.0 : dz) + MiteParticleRng.floatAt(++index) * 0.8F - 0.4F;
        float speed = (MiteParticleRng.floatAt(++index) * (float) Math.random() + 1.0F) * 0.15F;
        float length = (float) Math.sqrt(this.xd * this.xd + this.yd * this.yd + this.zd * this.zd);
        this.xd = this.xd / length * speed * 0.4F;
        this.yd = this.yd / length * speed * 0.4F + 0.1F;
        this.zd = this.zd / length * speed * 0.4F;
        if (smoke) {
            this.xd *= 0.1F;
            this.yd *= 0.1F;
            this.zd *= 0.1F;
            this.xd += dx;
            this.yd += dy;
            this.zd += dz;
            this.rCol = this.gCol = this.bCol = (float) (Math.random() * 0.3F);
            size *= 0.75F;
            size *= smokeScale;
            this.lifetime = (int) (8.0 / (Math.random() * 0.8 + 0.2));
            this.lifetime = (int) (this.lifetime * smokeScale);
        } else {
            this.xd = dx + (float) (Math.random() * 2.0 - 1.0) * 0.05F;
            this.yd = dy + (float) (Math.random() * 2.0 - 1.0) * 0.05F;
            this.zd = dz + (float) (Math.random() * 2.0 - 1.0) * 0.05F;
            this.rCol = this.gCol = this.bCol = canonicalRandom.nextFloat() * 0.3F + 0.7F;
            size = canonicalRandom.nextFloat() * canonicalRandom.nextFloat() * 6.0F + 1.0F;
            this.lifetime = (int) (16.0 / (canonicalRandom.nextFloat() * 0.8 + 0.2)) + 2;
        }
        this.canonicalSize = size;
        this.quadSize = 0.1F * size;
        this.hasPhysics = true; // nn.Z defaults false; bel explicitly sets Z=false (collision remains enabled).
        this.setSize(0.2F, 0.2F);
        this.setBoundingBox(this.getBoundingBox().move(0.0, -(double) (0.2F / 2.0F), 0.0));
    }

    public static MiteW10SnowballParticle create(ClientLevel level, double x, double y, double z,
            double dx, double dy, double dz, boolean smoke) {
        return new MiteW10SnowballParticle(level, x, y, z, dx, dy, dz, smoke, 2.5F);
    }

    /** bfl.java:2345 EnumParticle.smoke -> bel(...,1.0F); 2384 largesmoke -> bel(...,2.5F). */
    public static MiteW10SnowballParticle create(ClientLevel level, double x, double y, double z,
            double dx, double dy, double dz, boolean smoke, float smokeScale) {
        return new MiteW10SnowballParticle(level, x, y, z, dx, dy, dz, smoke, smokeScale);
    }

    @Override public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        if (this.age++ >= this.lifetime) this.remove();
        this.textureIndex = 7 - this.age * 8 / this.lifetime;
        this.yd += 0.004;
        this.move(this.xd, this.yd, this.zd);
        if (this.smoke && this.y == this.yo) {
            this.xd *= 1.1;
            this.zd *= 1.1;
        }
        float damping = this.smoke ? 0.96F : 0.9F;
        this.xd *= damping;
        this.yd *= damping;
        this.zd *= damping;
        if (this.onGround) {
            this.xd *= 0.7F;
            this.zd *= 0.7F;
        }
    }

    @Override public void move(double dx, double dy, double dz) {
        // nn.d: particle no-step collision resolves Y, then X, then Z. Keep the original 0.1F center offset.
        var box = this.getBoundingBox();
        var swept = box.expandTowards(dx, dy, dz);
        java.util.List<net.minecraft.world.phys.AABB> collisions = new java.util.ArrayList<>();
        for (var shape : this.level.getBlockCollisions(null, swept)) {
            for (var obstacle : shape.toAabbs()) if (obstacle.intersects(swept)) collisions.add(obstacle);
        }
        // abw.a:2035 uses the other entity's collision box; ordinary living entities return null.
        for (var entity : this.level.getEntities((net.minecraft.world.entity.Entity) null, swept.inflate(0.25))) {
            if (entity instanceof net.minecraft.world.entity.vehicle.boat.AbstractBoat
                    && entity.getBoundingBox().intersects(swept)) collisions.add(entity.getBoundingBox());
        }
        double originalX = dx, originalY = dy, originalZ = dz;
        var yMove = clip(box, collisions, 1, dy);
        dy = yMove.delta(); box = yMove.box();
        var xMove = clip(box, collisions, 0, dx);
        dx = xMove.delta(); box = xMove.box();
        var zMove = clip(box, collisions, 2, dz);
        dz = zMove.delta(); box = zMove.box();
        this.setBoundingBox(box);
        this.x = (box.minX + box.maxX) / 2.0;
        this.y = box.minY + (double) (0.2F / 2.0F);
        this.z = (box.minZ + box.maxZ) / 2.0;
        this.onGround = originalY != dy && originalY < 0.0;
        if (originalX != dx) this.xd = 0.0;
        if (originalY != dy) this.yd = 0.0;
        if (originalZ != dz) this.zd = 0.0;
    }

    private record AxisMove(net.minecraft.world.phys.AABB box, double delta) { }

    /** asx.calculate[XYZ]Offset + nn.applyLimitsFor[XYZ], with no modern VoxelShape epsilon. */
    private static AxisMove clip(net.minecraft.world.phys.AABB moving,
            java.util.List<net.minecraft.world.phys.AABB> collisions, int axis, double delta) {
        double[] min = {moving.minX, moving.minY, moving.minZ};
        double[] max = {moving.maxX, moving.maxY, moving.maxZ};
        double positiveLimit = Double.NaN, negativeLimit = Double.NaN;
        int first = axis == 0 ? 1 : 0;
        int second = axis == 2 ? 1 : 2;
        for (var obstacle : collisions) {
            double[] otherMin = {obstacle.minX, obstacle.minY, obstacle.minZ};
            double[] otherMax = {obstacle.maxX, obstacle.maxY, obstacle.maxZ};
            if (!(max[first] > otherMin[first]) || !(min[first] < otherMax[first])
                    || !(max[second] > otherMin[second]) || !(min[second] < otherMax[second])) continue;
            if (delta > 0.0 && max[axis] <= otherMin[axis]) {
                if (Double.isNaN(positiveLimit) || positiveLimit > otherMin[axis]) positiveLimit = otherMin[axis];
                double gap = otherMin[axis] - max[axis];
                if (gap < delta) delta = gap;
            }
            if (delta < 0.0 && min[axis] >= otherMax[axis]) {
                if (Double.isNaN(negativeLimit) || negativeLimit < otherMax[axis]) negativeLimit = otherMax[axis];
                double gap = otherMax[axis] - min[axis];
                if (gap > delta) delta = gap;
            }
        }
        if (!Double.isNaN(positiveLimit)) {
            max[axis] = positiveLimit;
            min[axis] = positiveLimit - (double) 0.2F;
        } else if (!Double.isNaN(negativeLimit)) {
            min[axis] = negativeLimit;
            max[axis] = negativeLimit + (double) 0.2F;
        } else {
            min[axis] += delta;
            max[axis] += delta;
        }
        return new AxisMove(new net.minecraft.world.phys.AABB(min[0], min[1], min[2], max[0], max[1], max[2]), delta);
    }

    private boolean previousPositionInitialized;
    @Override protected void extractRotatedQuad(net.minecraft.client.renderer.state.level.QuadParticleRenderState state,
            net.minecraft.client.Camera camera, org.joml.Quaternionf rotation, float partialTicks) {
        if (!this.previousPositionInitialized) {
            this.xo = this.x; this.yo = this.y; this.zo = this.z;
            this.previousPositionInitialized = true;
        }
        var cameraPos = camera.position();
        float x = (float) (this.x * partialTicks + this.xo * (1.0 - partialTicks) - cameraPos.x());
        float y = (float) (this.y * partialTicks + this.yo * (1.0 - partialTicks) - cameraPos.y());
        float z = (float) (this.z * partialTicks + this.zo * (1.0 - partialTicks) - cameraPos.z());
        this.extractRotatedQuad(state, rotation, x, y, z, partialTicks);
    }

    @Override public float getQuadSize(float partialTicks) {
        if (!this.smoke) return 0.1F * this.canonicalSize;
        float growth = ((float) this.age + partialTicks) / (float) this.lifetime * 32.0F;
        if (growth < 0.0F) growth = 0.0F;
        if (growth > 1.0F) growth = 1.0F;
        return 0.1F * (this.canonicalSize * growth);
    }
    @Override protected Layer getLayer() { return R196_SHEET; }
    @Override protected float getU0() { return (this.textureIndex % 16) / 16.0F; }
    @Override protected float getU1() { return this.getU0() + 0.0624375F; }
    @Override protected float getV0() { return (this.textureIndex / 16) / 16.0F; }
    @Override protected float getV1() { return this.getV0() + 0.0624375F; }
}
