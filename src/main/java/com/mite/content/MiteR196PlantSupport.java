package com.mite.content;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Actual initialized aqz constants, distinct from modern state.isSolidRender().
 * Source: original R196 JAR F828BC4C...; aqz:382-447, arm:156-162/267-269.
 * Unknown modern carriers retain the preexisting compatibility behavior only.
 */
public final class MiteR196PlantSupport {
    private MiteR196PlantSupport() { }
    private record Flags(boolean opaque, boolean solidOpaque) { }
    private static final class Table {
        static final Map<Integer,Flags> VALUES=read();
        private static Map<Integer,Flags> read() {
            var stream=MiteR196PlantSupport.class.getResourceAsStream("/data/mite/reference/r196_block_occlusion.tsv");
            if(stream==null)throw new IllegalStateException("Missing canonical block occlusion table");
            Map<Integer,Flags> result=new HashMap<>();
            try(var reader=new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))) {
                for(String line;(line=reader.readLine())!=null;) {
                    if(line.isBlank()||line.startsWith("#"))continue;
                    String[] fields=line.split("\t",-1);
                    if(fields.length!=4 || !(fields[2].equals("true")||fields[2].equals("false"))
                            || !(fields[3].equals("true")||fields[3].equals("false")))throw new IllegalStateException("Bad canonical occlusion row");
                    if(result.put(Integer.parseInt(fields[0]),new Flags(Boolean.parseBoolean(fields[2]),Boolean.parseBoolean(fields[3])))!=null)
                        throw new IllegalStateException("Duplicate canonical occlusion id");
                }
            }catch(java.io.IOException e){throw new IllegalStateException(e);}
            if(result.size()!=222)throw new IllegalStateException("Expected 221 registered blocks plus air");
            return Map.copyOf(result);
        }
    }
    private static Flags flags(BlockState state) {
        var projection=MiteCanonicalLightProjection.project(state);
        if(projection.canonicalIds().isEmpty())return null;
        Flags found=null;
        for(int id:projection.canonicalIds()) {
            Flags value=Table.VALUES.get(id);
            if(value==null || found!=null&&!found.equals(value))return null;
            found=value;
        }
        return found;
    }
    /** arm.d:156-162. Leaves are an independent explicit exception. */
    public static boolean supportsVine(BlockState state) {
        if(state.isAir())return false;
        if(MiteLeafDecay.leaves(state))return true;
        return solidOpaque(state);
    }
    /** aqz:1063-1074/2266-2271: non-always branch returns false, including its metadata stub. */
    public static boolean solidOpaque(BlockState state) {
        Flags flags=flags(state);
        return flags!=null?flags.solidOpaque():state.isSolidRender();
    }
    /** arv:84-87 plus abw:5537-5555. side=1 is queried on the block above. */
    public static boolean allowsWorkbenchBelow(BlockState above) {
        if(above.isAir())return true;
        if(!above.getFluidState().isEmpty()||MiteBlockSolidity.isSolid(above))return false;
        Block block=above.getBlock();
        // arf:189-191 / aru:85-86 / aoc:98-99, independent of face solidity.
        if(block instanceof SnowLayerBlock || block instanceof CarpetBlock
                || block instanceof EnchantingTableBlock || above.is(Blocks.LILY_PAD))return false;
        if(block instanceof StairBlock || block instanceof SlabBlock)
            return !MiteR196BlockFaces.isBottomFlatAndSolid(above);
        if(block instanceof PistonBaseBlock)
            return above.getValue(PistonBaseBlock.EXTENDED)&&above.getValue(PistonBaseBlock.FACING)!=Direction.UP;
        // ang:217 neighbor != cactus; anj/aot hide only side=0.
        if(block instanceof CactusBlock || block instanceof ChestBlock || block instanceof EnderChestBlock)return true;
        Flags flags=flags(above);
        return flags!=null?!flags.opaque():!MiteR196BlockFaces.isAlwaysOpaqueStandardFormCube(above);
    }
}
