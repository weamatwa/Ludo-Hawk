package View.skybound.art;

import java.util.List;
import java.util.Random;
import javafx.scene.image.*;
import javafx.scene.paint.*;
import static java.lang.Math.*;

/** Periodic value noise keeps the cliff wrap continuous at every octave. */
final class IslandTextures {
    private static final int N=1024;
    private static final float[] values=new float[65536];
    static {
        Random rng=new Random(239);
        for(int i=0;i<values.length;i++) values[i]=rng.nextFloat()*2-1;
    }

    static double noise(double x,double y,int period) {
        int i=(int)floor(x),j=(int)floor(y);
        double u=x-i,v=y-j;
        u=u*u*(3-2*u);
        v=v*v*(3-2*v);
        int a=(i+period)%period,b=(a+1)%period;
        int k=j*7919;
        return (1-v)*((1-u)*values[(k+a)&65535]+u*values[(k+b)&65535])
            +v*((1-u)*values[(k+7919+a)&65535]+u*values[(k+7919+b)&65535]);
    }

    final PhongMaterial rock=new PhongMaterial(Color.WHITE);
    final PhongMaterial green=new PhongMaterial(Color.WHITE);
    final PhongMaterial bark=new PhongMaterial(Color.web("#55412B"));
    final PhongMaterial water=new PhongMaterial(Color.WHITE);
    final PhongMaterial mist=new PhongMaterial(Color.WHITE);

    private static int channel(double x) { return (int)max(0,min(255,x)); }
    private static int rgb(double r,double g,double b) {
        return 0xff000000 | channel(r)<<16 | channel(g)<<8 | channel(b);
    }

    private static Image image(int[] data,int width) {
        int h=data.length/width;
        WritableImage result=new WritableImage(width,h);
        result.getPixelWriter().setPixels(0,0,width,h,PixelFormat.getIntArgbInstance(),data,0,width);
        return result;
    }

    IslandTextures() {
        int[] diffuse=new int[N*N],spec=new int[N*N],normal=new int[N*N];
        float[] relief=new float[N*N];
        Random rng=new Random(9523);
        java.util.stream.IntStream.range(0,N).parallel().forEach(y -> {
            Random grain=new Random(9523L+y*8191);
            for(int x=0;x<N;x++) {
                int i=y*N+x;
                double u=x/(double)N,v=y/(double)N;
                double mass=noise(u*12,v*6,12);
                double grit=noise(u*192,v*94,192)+.52*noise(u*512,v*256,512)+.58*(grain.nextFloat()-.5);
                double warp=noise(u*38,v*23,38)+.42*noise(u*86,v*51,86)+.18*grit;
                double h=v*39+mass*1.6+.42*warp;
                double bed=noise(u*8,h,8)+.5*noise(u*24,h*3,24);
                double crack=max(0,1-abs(noise(u*44+.52*warp,v*9,44))*8);
                double wet=max(0,noise(u*96+.4*warp,v*5,96)+.34*mass);
                double occlusion=1-.53*crack-.26*wet-.35*max(0,1-v*6);
                double shade=(138+36*mass+28*warp+37*bed+46*grit)*occlusion;
                double cool=v*v;
                diffuse[i]=rgb(shade*1.09-23*cool,shade*.96+3*cool,shade*.83+30*cool);
                relief[i]=(float)(1.8*bed+2*warp+.48*grit-1.9*crack-wet);
                int sheen=(int)(2+13*wet);
                spec[i]=rgb(sheen,sheen,sheen);
            }
        });
        for(int i=0;i<N*N;i++) {
            double dx=relief[i%N==0?i+N-1:i-1]-relief[i%N==N-1?i-N+1:i+1];
            double dy=relief[min(i+N,N*N-1)]-relief[max(i-N,0)];
            double s=127/sqrt(dx*dx+dy*dy+18.49);
            normal[i]=rgb(128+s*dx,128+s*dy,128+s*4.3);
        }
        rock.setDiffuseMap(image(diffuse,N));
        rock.setBumpMap(image(normal,N));
        rock.setSpecularMap(image(spec,N));
        rock.setSpecularColor(Color.gray(.45));
        rock.setSpecularPower(26);
        int[] moss=new int[N*128],flow=new int[128*256],fog=new int[128*128];
        for(int i=0;i<moss.length;i++) {
            double u=(i%N)/(double)N,v=(i/N)/128.;
            double f=noise(u*52,v*6,52)+.64*noise(u*215,v*25,215)+rng.nextFloat()-.5;
            double light=(1.25-.8*v)*max(.15,1+.54*f);
            moss[i]=rgb(92*light,123*light,49*light);
        }
        for(int i=0;i<flow.length;i++) {
            double u=(i%128)/128.,v=(i/128)/256.;
            double f=noise(v*6,u*18,6)+.66*noise(v*17,u*51,17)+.36*rng.nextFloat();
            int alpha=channel((140+110*f)*min(1,9*min(u,1-u)));
            flow[i]=alpha<<24 | channel(118+65*f)<<16 | channel(181+46*f)<<8 | 255;
            if(i<fog.length) {
                double d=max(0,1-hypot(2*u-1,4*v-1));
                fog[i]=channel(113*d*d)<<24 | 0xeaffff;
            }
        }
        green.setSpecularColor(Color.BLACK);
        green.setDiffuseMap(image(moss,N));
        water.setDiffuseMap(image(flow,128));

        mist.setDiffuseMap(image(fog,128));
        for(int i=0;i<flow.length;i++) flow[i]=(flow[i]&0xff000000)|0x456565;
        for(int i=0;i<fog.length;i++) fog[i]=(fog[i]&0xff000000)|0x879aab;
        water.setSelfIlluminationMap(image(flow,128));
        mist.setSelfIlluminationMap(image(fog,128));

    }

    /** The pictures of the usual rock, grass and water in a theme's colours; may be made on any thread. */
    record Paints(Image rock, Image cap, Image capLight, Image water) {
        static Paints of(Image rock, Image cap, Image water, Scenery.Land land) {
            Image rim=ThemeArt.recolour(cap,land.cap(),2.5);
            Image light=land.capShine()>0 ? ThemeArt.recolour(rim,List.of(Color.BLACK,
                land.cap().get(1).interpolate(Color.BLACK,1-land.capShine())),1) : null;
            return new Paints(ThemeArt.recolour(rock,land.rock(),1.5),rim,light,
                ThemeArt.recolour(water,land.water(),1));
        }
    }

    /** The same materials with a theme's pictures. The relief of the rock is shared. */
    IslandTextures(IslandTextures usual, Paints paints) {
        rock.setDiffuseMap(paints.rock());
        rock.setBumpMap(usual.rock.getBumpMap());
        rock.setSpecularMap(usual.rock.getSpecularMap());
        rock.setSpecularColor(Color.gray(.45));
        rock.setSpecularPower(26);
        green.setSpecularColor(Color.BLACK);
        green.setDiffuseMap(paints.cap());
        green.setSelfIlluminationMap(paints.capLight());
        water.setDiffuseMap(paints.water());
        water.setSelfIlluminationMap(usual.water.getSelfIlluminationMap());
        mist.setDiffuseMap(usual.mist.getDiffuseMap());
        mist.setSelfIlluminationMap(usual.mist.getSelfIlluminationMap());
    }

    static Image marble(boolean night) {
        int[] pixels=new int[N*N];
        java.util.stream.IntStream.range(0,pixels.length).parallel().forEach(i -> {
            double u=(i%N)/(double)N,v=(i/N)/(double)N;
            double f=noise(u*5,v*6,5)+.29*noise(u*17,v*14,17)+.09*noise(u*64,v*60,64);
            double vein=abs(noise(u*7+f,v*4+u*4,7));
            double tone=4+5*f+24/(1+vein*vein*1400);
            pixels[i]=night?rgb(249-tone,241-tone,224-tone):rgb(255-tone,249-tone,235-tone);
        });
        return image(pixels,N);
    }
}
