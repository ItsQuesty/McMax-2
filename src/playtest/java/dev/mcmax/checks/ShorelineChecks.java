package dev.mcmax.checks;

import dev.mcmax.water.Field;
import net.minecraft.block.*;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.CommandOutput;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;

/** Exercise the registered decorations against known shore profiles inside the disposable atlas. */
final class ShorelineChecks {
    private static boolean decorate(ServerWorld world,BlockPos at,Random random) {
        var feature=world.getRegistryManager().get(RegistryKeys.CONFIGURED_FEATURE)
            .getOrEmpty(Identifier.of("mcmax2","landscape_detail")).orElseThrow();
        return feature.generate(world,world.getChunkManager().getChunkGenerator(),random,at);
    }

    static void iceberg(ServerWorld world,BlockPos center) {
        Random random=Random.create(731947);
        for(int dz=-64;dz<=64;dz+=8)for(int dx=-64;dx<=64;dx+=8) {
            BlockPos at=new BlockPos(center.getX()+dx,190,center.getZ()+dz);
            if(Field.noise(world.getSeed()+117,at.getX(),at.getZ(),44)<=.52)continue;
            for(int y=1;y<=5;y++)world.setBlockState(at.down(y),Blocks.WATER.getDefaultState(),Block.NOTIFY_LISTENERS);
            world.setBlockState(at.down(6),Blocks.CLAY.getDefaultState(),Block.NOTIFY_LISTENERS);
            for(int i=0;i<32;i++)if(decorate(world,at,random)){
                for(int y=-5;y<=1;y++)if(!world.getBlockState(at.up(y)).isOf(Blocks.PACKED_ICE))
                    throw new AssertionError("Gap through authored iceberg at "+at.up(y));
                if(!world.getBlockState(at.down(6)).isOf(Blocks.CLAY))throw new AssertionError("Damaged seabed");
                return;
            }
        }
        throw new AssertionError("No iceberg in the polar fixture");
    }

    static void cypress(ServerWorld world,BlockPos center) {
        BlockPos base=new BlockPos(center.getX(),190,center.getZ());
        for(int z=-4;z<=4;z++)for(int x=-4;x<=4;x++) {
            BlockPos pos=base.add(x,0,z);
            world.setBlockState(pos.down(),Blocks.MUD.getDefaultState(),Block.NOTIFY_LISTENERS);
            if(x!=0 || z!=0)world.setBlockState(pos,Blocks.WATER.getDefaultState(),Block.NOTIFY_LISTENERS);
        }
        if(!decorate(world,base,Random.create(39)))throw new AssertionError("Cypress failed to root in mud");
        int roots=0;
        for(int z=-4;z<=4;z++)for(int x=-4;x<=4;x++) {
            BlockState state=world.getBlockState(base.add(x,0,z));
            if(!state.isOf(Blocks.MANGROVE_ROOTS))continue;
            if(!state.get(Properties.WATERLOGGED))throw new AssertionError("Submerged cypress root lost water");
            roots++;
        }
        if(roots==0)throw new AssertionError("No submerged cypress roots");
    }

    static void walkingDirections(ServerPlayerEntity player,BlockPos plot) {
        String output=guideOutput(player,"mcmax biomes plains");
        String target="poppy fields ("+plot.getX()+", "+plot.getZ()+")";
        if(!output.contains(target))throw new AssertionError("Missing atlas directions for "+target);
    }
    static void fieldNote(ServerPlayerEntity player) {
        String output=guideOutput(player,"mcmax biomes here");
        if(!output.contains("\n") || output.contains("field_note."))throw new AssertionError("Missing field note: "+output);
        org.slf4j.LoggerFactory.getLogger("mcmax-check").info("Underfoot guide: {}",output.replace('\n',' '));
    }
    private static String guideOutput(ServerPlayerEntity player,String command) {
        StringBuilder output=new StringBuilder();
        var source=player.getCommandSource().withLevel(0).withOutput(new CommandOutput() {
            public void sendMessage(Text message){output.append(message.getString());}
            public boolean shouldReceiveFeedback(){return true;}
            public boolean shouldTrackOutput(){return true;}
            public boolean shouldBroadcastConsoleToOps(){return false;}
        });
        player.getServer().getCommandManager().executeWithPrefix(source,command);
        return output.toString();
    }
}
