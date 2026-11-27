import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;
import java.util.SplittableRandom;

/** Bake original cloud volumes in linear light. Game frames only blend a small set of textured quads. */
class CloudAtlas {
    static final int SIZE=192, STEPS=38;
    record Puff(double x,double y,double z,double rx,double ry,double rz) {}
    static double unit(int x,int y,int z,int seed) {
        int h=x*0x632be5ab ^ y*0x85157af5 ^ z*0x9e3779b9 ^ seed;
        h=(h^(h>>>16))*0x7feb352d;h=(h^(h>>>15))*0x846ca68b;
        return ((h^(h>>>16))>>>8)*0x1.0p-24;
    }
    static double mix(double a,double b,double t){return a+(b-a)*t;}
    static double smooth(double f){f=Math.clamp(f,0,1);return f*f*(3-2*f);}
    static double noise(double x,double y,double z,int seed) {
        int i=(int)Math.floor(x),j=(int)Math.floor(y),k=(int)Math.floor(z);
        double a=smooth(x-i),b=smooth(y-j),c=smooth(z-k);
        return mix(mix(mix(unit(i,j,k,seed),unit(i+1,j,k,seed),a),mix(unit(i,j+1,k,seed),unit(i+1,j+1,k,seed),a),b),
                   mix(mix(unit(i,j,k+1,seed),unit(i+1,j,k+1,seed),a),mix(unit(i,j+1,k+1,seed),unit(i+1,j+1,k+1,seed),a),b),c);
    }
    static double density(Puff[] puffs,double x,double y,double z,int seed) {
        double shape=-2;
        for(Puff p:puffs){
            double u=(x-p.x)/p.rx,v=(y-p.y)/p.ry,w=(z-p.z)/p.rz;
            shape=Math.max(shape,1-u*u-v*v-w*w);
        }
        if(shape<-.43) return 0;
        double rough=.63*(noise(x*5,y*6,z*5,seed)-.50)+.28*(noise(x*13,y*15,z*13,seed+67)-.5)
            +.14*(noise(x*31,y*33,z*31,seed+83)-.5)+.06*(noise(x*70,y*70,z*70,seed+101)-.5);
        return smooth((shape+rough)*1.4)*smooth((y+.56+rough*.31)*10);
    }
    static int cloud(Puff[] puffs,double x,double y,int seed) {
        double transmit=1,light=0;
        for(int s=0;s<STEPS && transmit>.012;s++){
            double z=-1+(s+.5)*2/STEPS;
            double density=density(puffs,x,y,z,seed);
            if(density==0) continue;
            double a=1-Math.exp(-density*.43);
            double shadow=.95*density(puffs,x-.09,y+.15,z-.13,seed)+.86*density(puffs,x-.19,y+.32,z-.27,seed)
                +.67*density(puffs,x-.32,y+.52,z-.43,seed);
            double luminosity=.54+.35*Math.exp(-shadow*1.2)+.13*smooth((y+.48)*1.2);
            light+=transmit*a*luminosity;transmit*=1-a;
        }
        double alpha=1-transmit;
        if(alpha<.003) return 0x00dae0e4;
        double v=light/alpha;
        return ((int)(alpha*255)<<24)|((int)(Math.min(1,v*.99)*255)<<16)|
            ((int)(Math.min(1,v*1.01)*255)<<8)|(int)(Math.min(1,v*1.03)*255);
    }
    static int rain(double x,double y,int seed){
        double u=x+(1-y)*.115;
        double edge=smooth((.94-Math.abs(u))*4);
        double streak=.25+.5*noise(u*13,y*.52,0,seed)+.25*noise(u*48,y*1.55,0,seed+11);
        double a=edge*streak*smooth((1-y)*4)*smooth((y+.94)*.8);
        return ((int)(a*220)<<24)|0x9dabb8;
    }
    public static void main(String[] args) throws Exception {
        var image=new BufferedImage(SIZE*4,SIZE*2,BufferedImage.TYPE_INT_ARGB);
        for(int n=0;n<8;n++){
            int seed=0xbee3a+n*277;var r=new SplittableRandom(seed);
            Puff[] p=new Puff[19];p[0]=new Puff(0,-.23,0,.70,.27,.48);
            double tower=r.nextDouble(-.37,.37);
            for(int i=1;i<p.length;i++){
                double x=r.nextDouble(-.70,.70);
                double y=r.nextDouble(-.28,.17)+.33*Math.exp(-9*(x-tower)*(x-tower));
                p[i]=new Puff(x,y,r.nextDouble(-.31,.31),r.nextDouble(.15,.32),r.nextDouble(.18,.40),r.nextDouble(.24,.49));
            }
            int offsetX=n%4*SIZE,offsetY=n/4*SIZE;
            for(int j=0;j<SIZE;j++) for(int i=0;i<SIZE;i++){
                double x=(i+.5)*2/SIZE-1,y=1-(j+.5)*2/SIZE;
                image.setRGB(offsetX+i,offsetY+j,n==7?rain(x,y,seed):cloud(p,x,y,seed));
            }
        }
        Path output=Path.of(args[0]);Files.createDirectories(output.getParent());ImageIO.write(image,"png",output.toFile());
    }
}
