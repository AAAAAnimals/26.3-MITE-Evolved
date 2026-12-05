package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * MITE R196 的“材质盒查询 + 流体推流”（{@code abw.java:2923-2970}）。
 *
 * <p>canonical 语义：
 *
 * <ul>
 *   <li>{@code abw.a(bb, material, entity)}：逐整格扫描盒内方块，命中材质且
 *       {@code max_y + 1 >= 液面} 记为“在内”；若实体 {@code ax()}（可被流体推动），
 *       逐块累加流向，最后按 {@code 归一化 * 0.014} 增加实体速度（{@code :2962-2968}）；</li>
 *   <li>{@code nn.I()}（:1388-1407）：Y 两侧收缩 {@code 0.4}（高度 &lt;0.4 时各缩
 *       {@code height/2}），再各轴两侧收缩 {@code 0.001}；</li>
 *   <li>{@code sc.H()}（:67-70）：Y 两侧收缩 {@code 0.6F}，保留倒置边界。</li>
 * </ul>
 */
public final class MiteFluidQuery {
    private MiteFluidQuery() {
    }

    /** {@code abw.a(bb, akc.h, entity)}：盒内是否有水；{@code push} 时按 canonical 施加 0.014 推流。 */
    public static boolean scanWater(AABB box, Entity entity, Level level, boolean push) {
        return scanWater(new WaterBounds(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ), entity, level, push);
    }

    /** Raw asx bounds: unlike modern AABB the min/max may be inverted. */
    public record WaterBounds(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) { }

    public static boolean scanWater(WaterBounds box, Entity entity, Level level, boolean push) {
        // asx.java:582-601：getBlockCoordForMin = floor(min)；getBlockCoordForMax = ceil(max) - 1。
        int minX = Mth.floor(box.minX);
        int maxX = Mth.ceil(box.maxX) - 1;
        int minY = Mth.floor(box.minY);
        int maxY = Mth.ceil(box.maxY) - 1;
        int minZ = Mth.floor(box.minZ);
        int maxZ = Mth.ceil(box.maxZ) - 1;

        boolean inWater = false;
        Vec3 flow = Vec3.ZERO;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    pos.set(x, y, z);
                    // abw.java:2938-2940 canonical 判定的是**方块材质** `aqz.getBlock(id).cU == akc.h`，
                    // 现代 `FluidTags.WATER` 还包含 waterlogged 方块的流体状态（R196 无此方块形态），
                    // 故必须用方块本身来判，才与 canonical 的“水方块”集合一致。
                    if (!level.getBlockState(pos).is(Blocks.WATER)) {
                        continue;
                    }
                    FluidState fluid = level.getFluidState(pos);
                    // abw.java:2941 `fluid_top_y = y + 1 - apc.d(metadata)`，apc.d(meta) = (meta+1)/9：
                    // 源方块(meta 0) = y + 8/9，流动方块(meta n) = y + (8-n)/9。
                    // 现代 FluidState.getOwnHeight() = FlowingFluid.getOwnHeight = amount/9
                    // （`reference/mc-26.3-src/net/minecraft/world/level/material/FlowingFluid.java:460-461`），
                    // 源 amount=8 ⇒ 8/9，流动 amount=8-level ⇒ (8-level)/9 ⇒ 与 canonical 逐值相同。
                    double surface = y + fluid.getOwnHeight();
                    if (maxY + 1.0 < surface) {
                        continue;
                    }
                    inWater = true;
                    if (push && entity != null) {
                        if (fluid.getType() instanceof FlowingFluid flowing) {
                            flow = flow.add(flowing.getFlow(level, pos, fluid));
                        }

                    }
                }
            }
        }

        if (inWater && push && entity != null && flow.lengthSqr() > 0.0) {
            // abw.java:2962-2968：R196 将归一化流向加速度累加到实体速度。
            Vec3 flowAcceleration = flow.normalize().scale(0.014);
            entity.setDeltaMovement(entity.getDeltaMovement().add(flowAcceleration));
        }

        return inWater;
    }

    /** nn.I:1389-1394: symmetric shrink, then asx.e contracts every axis by 0.001. */
    public static WaterBounds skewedWaterBox(Entity entity) {
        return skewWaterBox(entity.getBoundingBox());
    }

    /** {@code nn.I():1389-1393} 的盒变换本体（供无实体调用的聚合入口复用）。 */
    public static WaterBounds skewWaterBox(AABB box) {
        double height = box.maxY - box.minY;
        double expansion = height < 0.4 ? height * -0.5 : -0.4;
        return new WaterBounds(box.minX + 0.001, box.minY - expansion + 0.001, box.minZ + 0.001,
                box.maxX - 0.001, box.maxY + expansion - 0.001, box.maxZ - 0.001);
    }

    /**
     * 聚合入口：canonical {@code nn.G():1364-1366}
     * {@code ae || world.F(floor(x), floor(y), floor(z)) || world.F(floor(x), floor(y + P), floor(z))}。
     *
     * <p>两段语义：
     *
     * <ul>
     *   <li><b>方块水</b>：{@code nn.I():1388-1407} 的 {@code abw.a(bb, akc.h, this)}，即 Y 收缩后逐格按
     *       <b>方块材质</b>判水（{@code abw.java:2938-2941}：{@code aqz.getBlock(id).cU == akc.h}，
     *       液面 {@code y + 1 - apc.d(meta)}），复用本类 {@link #scanWater(WaterBounds, Entity, Level, boolean)}；
     *       该处不传实体 ⇒ 不做 {@code ax()} 推流（{@code abw.java:2944-2951, 2962-2968}）；</li>
     *   <li><b>列级降水</b>：canonical 的 {@code abw.F(x,y,z):5317-5332} 两行调用（脚 {@code floor(minY)}、
     *       头 {@code floor(minY + P) = floor(maxY)}），与 {@code abw.isPrecipitatingAt:5300-5302}/
     *       {@code abw.isInRain:5308-5315} 同一组门（降水强度 {@code > 0.2}、生物群系降雨或血月、
     *       非冻结、见天、列降水高度 {@code <= y}）。端口按 {@code F-0022} 已登记的适配器
     *       {@link MiteAiWorld#isInRain(Level, int, int, int)} 调用，避免本类另建一份口径。</li>
     * </ul>
     *
     * <p>取整口径：canonical 用 {@code ls.c} = {@code floor}（{@code ls.java:31-34}）；x/z 取盒中心
     * （canonical 用实体 {@code posX/posZ}，标准 AABB 的中心与其同格）。{@code includePrecipitation=false}
     * 时只做第一段，供只需要 {@code ae} 语义（{@code nn.H():1368-1370}）的调用点使用。
     */
    public static boolean scanWaterBox(Level level, AABB box, boolean includePrecipitation) {
        if (scanWater(skewWaterBox(box), null, level, false)) {
            return true;
        }
        if (!includePrecipitation) {
            return false;
        }
        int x = Mth.floor((box.minX + box.maxX) * 0.5);
        int z = Mth.floor((box.minZ + box.maxZ) * 0.5);
        return MiteAiWorld.isInRain(level, x, Mth.floor(box.minY), z)
                || MiteAiWorld.isInRain(level, x, Mth.floor(box.maxY), z);
    }

    /**
     * {@code abw.java:2971-2994 a(asx bb, akc material)}：二参「材质是否在盒内」版本。
     *
     * <p><b>它与三参推流版取整不同</b>：二参版用 {@code ls.c(min) .. ls.c(max + 1.0)}（上界开区间），
     * 即**贴着盒边界的整格也算实体接触**；三参版用 {@code ceil(max) - 1}。两者在 max 恰为整数时结论相反，
     * 故不能共用同一份取整。
     */
    public static boolean scanMaterial(WaterBounds box, Level level, Block block) {
        int minX = Mth.floor(box.minX);
        int maxX = Mth.floor(box.maxX + 1.0);
        int minY = Mth.floor(box.minY);
        int maxY = Mth.floor(box.maxY + 1.0);
        int minZ = Mth.floor(box.minZ);
        int maxZ = Mth.floor(box.maxZ + 1.0);

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = minX; x < maxX; x++) {
            for (int y = minY; y < maxY; y++) {
                for (int z = minZ; z < maxZ; z++) {
                    pos.set(x, y, z);
                    if (level.getBlockState(pos).is(block)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * {@code nn.java:1410-1423 a(akc)}：**眼睛是否泡在指定材质里**（R196 的 {@code a(material)}）。
     *
     * <p>canonical 原文逐行对应：
     *
     * <pre>{@code
     * double var2 = this.v + this.f();          // 眼高 = posY + getEyeHeight()
     * int var4 = ls.c(this.u);                  // floor(x)
     * int var5 = ls.d(ls.c(var2));              // floor(eyeY)
     * int var6 = ls.c(this.w);                  // floor(z)
     * int var7 = this.q.a(var4, var5, var6);
     * if (var7 != 0 && aqz.s[var7].cU == par1Material) {
     *    float var8 = apc.d(this.q.h(var4, var5, var6)) - 0.11111111F;  // meta/9
     *    float var9 = var5 + 1 - var8;                                 // 液面 = y + 1 - meta/9
     *    return var2 < var9;                                           // 眼睛低于液面才算“在内”
     * }
     * return false;
     * }</pre>
     *
     * <p><b>液面口径与 {@link #scanWater(WaterBounds, Entity, Level, boolean)} 不同，不能共用</b>：
     * 这里 {@code apc.d(meta) = (meta >= 8 ? 0 : (meta + 1) / 9.0F)} 又被减去 {@code 1/9}（{@code :1417}），
     * 所以源方块（{@code meta == 0}）液面 = {@code y + 1.0}；而 {@code abw.java:2941} 的盒扫用
     * {@code y + 1 - apc.d(meta)}，源方块是 {@code y + 8/9}。本方法<b>逐位复刻 canonical 的 float
     * 运算路径</b>（{@code d(meta)} → float 减 {@code 0.11111111F} → {@code var9} float 减法，比较时才升
     * double），不走 {@code getOwnHeight() + 1/9} 的 double 捷径——两条路径在边界例（流动
     * {@code meta=1}、{@code y=0}、{@code eyeY=0.88888889882299638}）判定相反（float 阈值
     * {@code 0.8888888955116272} vs double 捷径 {@code 0.88888890213436555}，W06 审计
     * {@code W06-AUDIT-20261027.json:34} 留证），忠实红线要求以 canonical 为准。
     */
    public static boolean isInsideOfMaterial(Entity entity, Block block) {
        Level level = entity.level();
        double eyeY = entity.getY() + entity.getEyeHeight();
        int x = Mth.floor(entity.getX());
        int y = Mth.floor(eyeY);
        int z = Mth.floor(entity.getZ());
        BlockPos pos = new BlockPos(x, y, z);
        if (!level.getBlockState(pos).is(block)) {
            return false;
        }
        net.minecraft.world.level.block.state.BlockState state = level.getBlockState(pos);
        net.minecraft.world.level.material.FluidState fluid = state.getFluidState();
        // canonical 液体方块 metadata：0=源、8=下落、1..7=流动（1 最满）。
        // 下落在 26.3 是液体方块上的 BlockStateProperties.FALLING（FluidState 无 isFalling()）。
        int meta;
        if (state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.FALLING)
                && state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FALLING)) {
            meta = 8;
        } else if (fluid.isSource()) {
            meta = 0;
        } else {
            meta = fluid.getAmount();
        }
        // apc.java:51-56 d(meta) = (meta >= 8 ? 0 : (meta + 1) / 9.0F)，float 除法。
        float d = meta >= 8 ? 0.0F : (meta + 1) / 9.0F;
        float var8 = d - 0.11111111F;   // nn.java:1417，float 减法
        float var9 = y + 1 - var8;      // nn.java:1418，float 减法（y+1 先升 float）
        return eyeY < (double) var9;    // nn.java:1419，比较时 var9 才升 double
    }

    /**
     * {@code nn.java:1444-1446 J()}（R196 的 isInLava）：{@code this.q.a(this.E.b(-0.1F, -0.4F, -0.1F), akc.i)}。
     *
     * <p>即「包围盒四向收 {@code 0.1F}、上下各收 {@code 0.4F}」后查**熔岩方块材质**（不是流体状态），
     * 且用二参版的贴边取整。现代 {@code Entity.isInLava()} 只把盒收 {@code 0.001} 并以
     * 「液面 > minY」判定，浅熔岩边缘会误判为在岩浆中，故必须按 canonical 盒与取整另算。
     */
    public static boolean isInLava(Entity entity) {
        AABB box = entity.getBoundingBox();
        return scanMaterial(new WaterBounds(box.minX + 0.1F, box.minY + 0.4F, box.minZ + 0.1F,
                box.maxX - 0.1F, box.maxY - 0.4F, box.maxZ - 0.1F), entity.level(), Blocks.LAVA);
    }

    /** sc.H:69 / asx.b:101-108. Keep inverted bounds for short squid boxes. */
    public static WaterBounds squidAirBox(Entity entity) {
        AABB box = entity.getBoundingBox();
        double expansion = -0.6F;
        return new WaterBounds(box.minX, box.minY - expansion, box.minZ,
                box.maxX, box.maxY + expansion, box.maxZ);
    }
}
