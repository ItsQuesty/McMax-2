package dev.mcmax.water;

import dev.mcmax.wilds.ContinentalSource;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.SnowBlock;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.Heightmap;
import org.slf4j.LoggerFactory;

/** Inspect the icefield located on seed 731947, then exercise a cross-section in that real glacier. */
public final class GlacierGameChecks {
    public static BlockPos verify(ServerWorld world, ContinentalSource land) {
        BlockPos surface=null;
        for(int radius=0;radius<=128 && surface==null;radius+=4){
            for(int dx=-radius;dx<=radius && surface==null;dx+=4)for(int dz=-radius;dz<=radius;dz+=4){
                if(Math.max(Math.abs(dx),Math.abs(dz))!=radius)continue;
                int x=-16736+dx,z=-3936+dz;
                if(!land.glacial(x,z))continue;
                var at=world.getTopPosition(Heightmap.Type.WORLD_SURFACE,new BlockPos(x,0,z)).down();
                if(world.getBiome(at).getKey().orElseThrow().getValue().getPath().equals("striated_glacier")
                    && world.getBlockState(at.down(2)).isOf(Blocks.PACKED_ICE)){
                    surface=at;break;
                }
            }
        }
        if(surface==null)throw new AssertionError("Missing Striated Glacier in the surveyed icefield");
        String biome="striated_glacier";
        int ice=0;
        for(int d=0;d<15;d++){
            var block=world.getBlockState(surface.down(d));
            if(block.isOf(Blocks.BLUE_ICE) || block.isOf(Blocks.PACKED_ICE))ice++;
        }
        if(ice<3)throw new AssertionError("Glacial ice column is too shallow at "+surface);
        checkCycle(world,land,surface);
        LoggerFactory.getLogger("mcmax-check").info("Natural {} at {} contained {} layers of ice; verified snow compaction, downhill ice transfer, protected terrain and meltwater",biome,surface,ice);
        return surface;
    }

    private static void checkCycle(ServerWorld world, ContinentalSource land, BlockPos source) {
        var state=world.getPersistentStateManager().getOrCreate(WaterworksState.TYPE,"mcmax_watersheds");
        var snow=new WatershedMod.Forcing(.8,-5,0,0,1011,false);
        var frost=new WatershedMod.Forcing(0,-3,0,0,1012,false);
        var thaw=new WatershedMod.Forcing(0,7,0,0,1012,false);
        // A small controlled slope within the discovered natural glacier isolates the three transfers.
        var till=source.east().down(3);
        for(Direction d:Direction.Type.HORIZONTAL){
            BlockPos side=source.offset(d);int x=side.getX(),z=side.getZ();
            world.getChunk(x>>4,z>>4);
            BlockPos bed=d==Direction.EAST?till:side;
            int top=world.getTopY(Heightmap.Type.WORLD_SURFACE,x,z);
            for(int y=bed.getY()+1;y<=top;y++)
                world.setBlockState(new BlockPos(x,y,z),Blocks.AIR.getDefaultState(),Block.NOTIFY_LISTENERS);
            world.setBlockState(bed,Blocks.GRAVEL.getDefaultState(),Block.NOTIFY_LISTENERS);
        }
        world.setBlockState(source.down(2),Blocks.BLUE_ICE.getDefaultState(),Block.NOTIFY_LISTENERS);
        world.setBlockState(source,Blocks.PACKED_ICE.getDefaultState(),Block.NOTIFY_LISTENERS);
        if(!Blocks.SNOW.getDefaultState().canPlaceAt(world,source.up()))throw new AssertionError("Snow cannot settle on natural glacier ice");
        world.setBlockState(source.down(),Blocks.SNOW_BLOCK.getDefaultState(),Block.NOTIFY_LISTENERS);
        world.setBlockState(source,Blocks.SNOW.getDefaultState().with(SnowBlock.LAYERS,8),Block.NOTIFY_LISTENERS);
        GlacierProcess.update(world,land,state,source.getX(),source.getZ(),snow);
        if(!world.getBlockState(source).isOf(Blocks.SNOW_BLOCK) || !world.getBlockState(source.down()).isOf(Blocks.PACKED_ICE))
            throw new AssertionError("Glacial snowpack did not compact");
        GlacierProcess.update(world,land,state,source.getX(),source.getZ(),frost);
        if(!world.isAir(source) || !world.getBlockState(till.up()).isOf(Blocks.PACKED_ICE))
            throw new AssertionError("A block of ice did not transfer downslope from "+source+" to "+till.up());
        GlacierProcess.update(world,land,state,source.getX(),source.getZ(),thaw);
        if(FiniteWater.units(world.getBlockState(source.down()))!=8)throw new AssertionError("Ice did not release eight meltwater units");
        var runtime=WatershedMod.runtime(world);
        runtime.queueEdit(till.up(),false);runtime.tick();
        GlacierProcess.update(world,land,state,till.getX(),till.getZ(),thaw);
        var saved=WaterworksState.TYPE.deserializer().apply(state.writeNbt(new NbtCompound(),world.getRegistryManager()),world.getRegistryManager());
        if(!world.getBlockState(till.up()).isOf(Blocks.PACKED_ICE) || !saved.protectedIce.contains(Field.key(till.getX(),till.getZ())))
            throw new AssertionError("An edited glacier column lost its protection");
    }
    private GlacierGameChecks() {}
}
