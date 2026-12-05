package com.mite.content;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.level.block.state.BlockState;

/** anf:36-46/apb:25-27, exact canonical material names from the existing registration table. */
public final class MiteMountedMaterials {
    private MiteMountedMaterials() {}
    private static final Set<String> BUTTON_DENIED=Set.of("dirt","grass","sand","snow","crafted_snow",
            "tree_leaves","pumpkin","cloth","glass","sponge");
    private static final class Materials {
        static final Map<Integer,String> VALUES=read();
        private static Map<Integer,String> read() {
            Map<Integer,String> values=new HashMap<>();
            var stream=MiteMountedMaterials.class.getResourceAsStream("/data/mite/reference/r196_block_props.tsv");
            if(stream==null)throw new IllegalStateException("Missing canonical block material table");
            try(var reader=new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))) {
                for(String line;(line=reader.readLine())!=null;) {
                    if(line.isBlank()||line.startsWith("#"))continue;
                    var row=line.split("\t",-1);values.put(Integer.parseInt(row[0]),row[3]);
                }
            } catch(java.io.IOException e) {throw new IllegalStateException(e);}
            return Map.copyOf(values);
        }
    }
    public static boolean suitable(BlockState support,boolean lever) {
        for(int id:MiteCanonicalLightProjection.project(support).canonicalIds()) {
            String material=Materials.VALUES.get(id);
            if(material!=null && (BUTTON_DENIED.contains(material) || lever&&"clay".equals(material)))return false;
        }
        return true;
    }
}
