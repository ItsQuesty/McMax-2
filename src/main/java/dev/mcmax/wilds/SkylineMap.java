package dev.mcmax.wilds;

import com.github.xandergos.terraindiffusionmc.pipeline.LocalTerrainProvider;
import com.github.xandergos.terraindiffusionmc.pipeline.WorldPipelineModelConfig;
import com.github.xandergos.terraindiffusionmc.world.WorldScaleManager;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Low-resolution topography for the horizon while detailed chunks are still generating. */
public record SkylineMap(int x,int z,int step,short[] heights) implements CustomPayload {
    public static final int WIDTH=33;
    public static final Id<SkylineMap> ID=new Id<>(Identifier.of("mcmax2","skyline"));
    public static final PacketCodec<RegistryByteBuf,SkylineMap> CODEC=PacketCodec.of(SkylineMap::write,SkylineMap::read);
    public Id<SkylineMap> getId(){return ID;}
    private void write(RegistryByteBuf b){
        b.writeInt(x);b.writeInt(z);b.writeVarInt(step);
        for(short h:heights)b.writeShort(h);
    }
    private static SkylineMap read(RegistryByteBuf b){
        int x=b.readInt(),z=b.readInt(),step=b.readVarInt();
        if(step<=0)throw new IllegalArgumentException("Invalid skyline spacing");
        short[] heights=new short[WIDTH*WIDTH];
        for(int i=0;i<heights.length;i++)heights[i]=b.readShort();
        return new SkylineMap(x,z,step,heights);
    }
    public static SkylineMap sample(int x,int z, double metersPerBlock) throws Exception {
        int step=32*WorldPipelineModelConfig.latentCompression()*WorldScaleManager.getCurrentScale();
        int gx=Math.floorDiv(x,step)-WIDTH/2,gz=Math.floorDiv(z,step)-WIDTH/2;
        var grid=LocalTerrainProvider.getPipelineCoarse(gz,gx,gz+WIDTH,gx+WIDTH);
        short[] heights=new short[WIDTH*WIDTH];
        for(int i=0;i<heights.length;i++){
            double root=grid.data[i]/Math.max(.000001,grid.data[6*heights.length+i]);
            int base=(int)(63+Math.max(0,Math.copySign(root*root,root))/metersPerBlock);
            heights[i]=(short)(base+ContinentalSource.mountainLift(base));
        }
        return new SkylineMap(gx*step+step/2,gz*step+step/2,step,heights);
    }
    public double height(double worldX,double worldZ){
        double u=(worldX-x)/step,v=(worldZ-z)/step;
        int i=(int)Math.floor(u),j=(int)Math.floor(v);
        if(i<0 || j<0 || i>=WIDTH-1 || j>=WIDTH-1)return 63;
        int k=i+j*WIDTH;
        return (1-v+j)*((1-u+i)*heights[k]+(u-i)*heights[k+1])
            +(v-j)*((1-u+i)*heights[k+WIDTH]+(u-i)*heights[k+WIDTH+1]);
    }
}
