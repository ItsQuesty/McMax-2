package dev.mcmax.wilds;

import com.mojang.serialization.Codec;
import dev.mcmax.water.Field;
import java.util.List;
import net.minecraft.block.*;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.gen.feature.*;
import net.minecraft.world.gen.feature.util.FeatureContext;

/** Low colonies share a dominant species. Look below leaves so woods have a walkable forest floor. */
final class HabitatPatch extends Feature<HabitatPatch.Species> {
    record Species(List<BlockState> palette) implements FeatureConfig {
        static final Codec<Species> CODEC=BlockState.CODEC.listOf(1,8).fieldOf("palette")
            .xmap(Species::new,Species::palette).codec();
    }
    HabitatPatch(){super(Species.CODEC);}

    @Override public boolean generate(FeatureContext<Species> context) {
        var world=context.getWorld();
        var random=context.getRandom();
        BlockPos origin=context.getOrigin();
        var palette=context.getConfig().palette();
        double band=Field.noise(world.getSeed()+3919,origin.getX(),origin.getZ(),28);
        int dominant=Math.min((int)(band*palette.size()),palette.size()-1);
        int companion=(dominant+1)%palette.size();
        boolean placed=false;
        for(int i=0;i<13;i++) {
            // Radial Gaussian-like clustering creates natural organic flower drifts instead of uniform squares.
            int dx=(random.nextInt(7)-3)+(random.nextInt(7)-3);
            int dz=(random.nextInt(7)-3)+(random.nextInt(7)-3);
            BlockPos pos=world.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,origin.add(dx,0,dz));
            // This heightmap counts branches. A bounded search reaches shaded ground without entering caves.
            for(int j=0;j<24;j++) {
                var below=world.getBlockState(pos.down());
                if(!below.isAir() && !below.isIn(BlockTags.LEAVES) && !below.isReplaceable())break;
                pos=pos.down();
            }
            var floor=world.getBlockState(pos.down());
            if(floor.isIn(BlockTags.LEAVES) || floor.isIn(BlockTags.LOGS)
                || !floor.isSideSolidFullSquare(world,pos.down(),net.minecraft.util.math.Direction.UP)
                    && !floor.isOf(Blocks.MUD))continue;
            int roll=random.nextInt(10);
            var plant=palette.get(roll<6?dominant:roll<8?companion:random.nextInt(palette.size()));
            if(plant.getBlock() instanceof WildBerryBush bush) plant=bush.ripeState(random);
            else if(plant.isOf(Blocks.SWEET_BERRY_BUSH)) plant=plant.with(SweetBerryBushBlock.AGE,random.nextInt(3)==0?2:3);
            var old=world.getBlockState(pos);
            if(plant.getBlock() instanceof WaterLotusBlock || plant.getBlock() instanceof MarineBlocks.DuckweedBlock) {
                if(old.isOf(Blocks.WATER) && world.isAir(pos.up()) && plant.canPlaceAt(world,pos.up()) && world.isValidForSetBlock(pos.up()))
                    placed|=world.setBlockState(pos.up(),plant,Block.NOTIFY_LISTENERS);
                continue;
            }
            boolean waterPlant=plant.isOf(Blocks.SEAGRASS) || plant.isOf(Blocks.SEA_PICKLE)
                || plant.getBlock() instanceof CoralFanBlock || plant.getBlock() instanceof SeaLettuceBlock
                || plant.getBlock() instanceof MarineBlocks.AquaticFloraBlock;
            if(waterPlant ? !old.isOf(Blocks.WATER) : !old.isAir() && !old.isOf(Blocks.SHORT_GRASS))continue;
            // Natural vertical layering: occasional tall ferns/grasses beside sword fern or prairie grass drifts!
            if(!waterPlant && random.nextInt(7)==0 && world.isAir(pos.up()) && !world.isOutOfHeightLimit(pos.up())) {
                if(plant.isOf(WildPlant.SWORD_FERN) && Blocks.LARGE_FERN.getDefaultState().canPlaceAt(world,pos) && world.isValidForSetBlock(pos.up())) {
                    TallPlantBlock.placeAt(world,Blocks.LARGE_FERN.getDefaultState(),pos,Block.NOTIFY_LISTENERS);
                    placed=true;
                    continue;
                }
                if((plant.isOf(WildPlant.BLUESTEM) || plant.isOf(WildPlant.OATS))
                    && Blocks.TALL_GRASS.getDefaultState().canPlaceAt(world,pos) && world.isValidForSetBlock(pos.up())) {
                    TallPlantBlock.placeAt(world,Blocks.TALL_GRASS.getDefaultState(),pos,Block.NOTIFY_LISTENERS);
                    placed=true;
                    continue;
                }
            }
            if(plant.canPlaceAt(world,pos) && world.isValidForSetBlock(pos))
                placed|=world.setBlockState(pos,plant,Block.NOTIFY_LISTENERS);
        }
        return placed;
    }
}
