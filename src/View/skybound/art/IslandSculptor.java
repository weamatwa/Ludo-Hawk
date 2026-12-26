package View.skybound.art;

import Model.PlayerColor;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import javafx.geometry.Point3D;
import javafx.scene.Group;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.*;
import javafx.scene.paint.*;
import javafx.scene.shape.*;
import static java.lang.Math.*;
import static View.skybound.art.SkyboundArt.*;

/** The deck and cliffs share a unit diameter reference frame with +Y down. */
final class IslandSculptor {
    private record Key(PlayerColor color, long bucket, int homes, boolean seated, boolean night, String theme) {
        boolean usualOf(Key k) {
            return theme.isEmpty() && color==k.color && homes==k.homes && seated==k.seated && night==k.night;
        }
    }
    private final Map<Key, Island> cache = new LinkedHashMap<>(32,.75f,true);
    private final Image[] slabs = new Image[2];
    private final Map<PlayerColor, Terrain> terrain = new EnumMap<>(PlayerColor.class);
    private IslandTextures maps;
    /** The same in the colours of the theme shown now, or null. */
    private IslandTextures themed;
    private Scenery themedFor;
    private CompletableFuture<IslandTextures.Paints> prepared;
    private Scenery preparedFor;
    private final Mesh deck = new Mesh(), trim = new Mesh(), enamel = new Mesh(), base = new Mesh();

    ArtKit.Island3D get(PlayerColor color, double size, int homes, boolean seated, boolean night, Color gem,
                         Scenery theme) {
        String name = theme==null?"":theme.theme();
        Key key = new Key(color, round(size*16), homes, seated, night, name);
        Island result = cache.get(key);
        if (result == null) {
            if (maps==null) maps = new IslandTextures();
            int slab = night?1:0;
            if (slabs[slab]==null) slabs[slab] = IslandTextures.marble(night);
            result = new Island(key,gem,terrain.computeIfAbsent(color, Terrain::new),maps(theme),slabs[slab],theme);
            // a piece has just come home: what it brings grows before the players' eyes
            if (homes>0 && cache.containsKey(new Key(color, round(size*16), homes-1, seated, night, name)))
                result.garden.grow();
            cache.put(key,result);
            if (cache.size()>32) cache.remove(cache.keySet().iterator().next());
        }
        if (result.size == size) return result;
        result.size = size;
        result.scale.setX(size/UNIT);
        result.scale.setY(size/UNIT);
        result.scale.setZ(size/UNIT);
        return result;
    }

    private IslandTextures maps(Scenery theme) {
        if (theme==null) return maps;
        if (!theme.equals(themedFor)) {
            prepare(theme);
            themed=new IslandTextures(maps,prepared.join());
            themedFor=theme;
        }
        return themed;
    }

    /** Colours the textures of {@code theme} in the background. */
    void prepare(Scenery theme) {
        if (maps==null || theme.equals(preparedFor)) return;
        Image rock=maps.rock.getDiffuseMap(), cap=maps.green.getDiffuseMap(), water=maps.water.getDiffuseMap();
        preparedFor=theme;
        prepared=CompletableFuture.supplyAsync(() -> IslandTextures.Paints.of(rock,cap,water,theme.land()));
    }

    /** Lets go of the islands and textures of the theme before; what was prepared for {@code next} stays. */
    void forgetTheme(Scenery next) {
        cache.keySet().removeIf(k -> !k.theme.isEmpty());
        themed=null;
        themedFor=null;
        if (next==null || !next.equals(preparedFor)) {
            prepared=null;
            preparedFor=null;
        }
    }

    // Keep world scale near unity for the JavaFX lighting shader.
    static final double UNIT=512;
    static final double TAU = 2*PI, OFFSET = .158;

    private final class Island implements ArtKit.Island3D {
        final Group geometry = new Group();
        final Group root = new Group(geometry);
        final javafx.scene.transform.Scale scale = new javafx.scene.transform.Scale();
        final MeshView[] shards = new MeshView[3];
        final TriangleMesh water;
        final float[] coords;
        final float[] scroll;
        final IslandGarden garden;
        final Key key;
        final Image top;
        /** The waterfall hangs still, as ice. */
        final boolean frozen;
        double size;

        Island(Key k, Color gem, Terrain land, IslandTextures maps, Image slab, Scenery theme) {
            key = k;
            geometry.getTransforms().add(scale);
            Color gold = tint(hex(k.night?"FDC774":"C28F42"),k.seated);
            gem = tint(gem,k.seated);
            PhongMaterial metal = material(gold, null, 64);
            PhongMaterial jewel = material(gem, null, 28);

            if (deck.mesh.getPoints().size()==0) {
                for (int i=0;i<4;i++) quadrant(deck,i);
                lathe(trim,.388,.003,.399,.009,.402,.015,.402,.024,.398,.028);
                lathe(enamel,.398,.028,.398,.047);
                lathe(trim,.398,.047,.402,.051,.401,.057,.392,.062);
                lathe(base,.392,.062,.383,.077,.362,.086,.001,.086);
                lathe(trim,.383,.077,.384,.082,.359,.092);
            }
            Island usual = theme==null ? null : cache.values().stream().filter(i -> i.key.usualOf(k))
                .findAny().orElse(null);
            // the picture on top is the same in every theme
            top = usual!=null ? usual.top : inlay(k,gem,gold,slab);
            PhongMaterial plate = material(theme!=null ? theme.land().stone() : hex(k.night ? "B4C8F2" : "FFF7EA"),
                top, 16);
            // the lamps stand low over the islands: marble gives some light of its own, or it turns grey
            plate.setSelfIlluminationMap(glow(top, theme!=null ? theme.land().shine() : k.night ? .14 : .33));
            geometry.getChildren().add(deck.view(plate));
            geometry.getChildren().addAll(trim.view(metal), enamel.view(jewel),
                base.view(new PhongMaterial(theme!=null?theme.land().under():k.night?hex("728498"):hex("DCC5A2"))));

            geometry.getChildren().addAll(land.cliff.view(maps.rock), land.moss.view(maps.green),
                land.roots.view(maps.bark));
            frozen = theme!=null && theme.theme().equals("frost");
            if (theme!=null) geometry.getChildren().add(ThemeDecor.of(theme));
            for (int i=0;i<3;i++) {
                MeshView shard = shards[i] = land.chips[i].view(maps.rock);
                shard.setTranslateX(UNIT*(i==0?-.376:i==1?.378:-.306));
                shard.setTranslateZ(UNIT*(i==0?-.025:.072));
                geometry.getChildren().add(shard);
            }
            garden = new IslandGarden(k.homes,k.seated,k.night,gold,gem,maps,k.color.ordinal(),theme);
            geometry.getChildren().add(garden.node());
            Mesh falls = land.falls();
            water = falls.mesh;
            coords = water.getTexCoords().toArray(null);
            scroll = coords.clone();
            MeshView stream = falls.view(maps.water);
            stream.setCullFace(CullFace.NONE);
            MeshView spray = land.spray.view(maps.mist);
            spray.setCullFace(CullFace.NONE);
            spray.setId(ArtKit.Island3D.SPRAY);
            geometry.getChildren().addAll(stream,spray);
            animate(0);
        }

        public Group node() { return root; }

        public Point3D socket(int i) {
            return new Point3D((i%2==0?-OFFSET:OFFSET)*size,0,(i<2?-OFFSET:OFFSET)*size);
        }

        public void animate(double t) {
            float offset = frozen?0:(float)((t*.79)%1);
            for (int i=0;i<coords.length;i+=2) {
                scroll[i]=coords[i];
                scroll[i+1]=coords[i+1]-offset;
            }
            water.getTexCoords().setAll(scroll);
            garden.animate(t);
            for (int i=0;i<3;i++)
                shards[i].setTranslateY(UNIT*(.413+.082*i+.016*sin(1.3*t+2*i)));
        }
    }

    private static PhongMaterial material(Color c, Image map, int shine) {
        PhongMaterial m = new PhongMaterial(c);
        m.setDiffuseMap(map);
        if (shine>0) {
            m.setSpecularColor(hex(shine==64?"BF9952":shine==16?"101010":"251D19"));
            m.setSpecularPower(shine);
        }
        return m;
    }

    // One vertex index per UV. Rows progress from the centre outward, then down.
    static final class Mesh {
        final TriangleMesh mesh = new TriangleMesh(VertexFormat.POINT_NORMAL_TEXCOORD);
        final List<int[]> seams = new ArrayList<>();

        int point(double x,double y,double z,double u,double v) {
            int id = mesh.getPoints().size()/3;
            mesh.getPoints().addAll((float)(UNIT*x),(float)(UNIT*y),(float)(UNIT*z));
            mesh.getTexCoords().addAll((float)u,(float)v);
            return id;
        }

        void face(int a,int b,int c) {
            mesh.getFaces().addAll(a,a,a,b,b,b,c,c,c);
        }

        void join(int[] inner,int[] outer) {
            for (int i=0;i<inner.length;i++) {
                int j=(i+1)%inner.length;
                face(inner[i],outer[i],outer[j]);
                if (inner[i]!=inner[j]) face(inner[i],outer[j],inner[j]);
            }
        }

        void strip(int[] prev,int[] row) {
            seams.add(new int[]{row[0],row[row.length-1]});
            if (prev==null) return;
            for(int i=1;i<row.length;i++) {
                face(prev[i-1],row[i-1],row[i]);
                face(prev[i-1],row[i],prev[i]);
            }
        }

        // Area-weighted face normals. Duplicate UVs at the wrap share a normal.
        void smooth() {
            float[] p=mesh.getPoints().toArray(null), n=new float[p.length];
            int[] f=mesh.getFaces().toArray(null);
            for(int i=0;i<f.length;i+=9) {
                int a=f[i]*3,b=f[i+3]*3,c=f[i+6]*3;
                float x=p[b]-p[a],y=p[b+1]-p[a+1],z=p[b+2]-p[a+2];
                float u=p[c]-p[a],v=p[c+1]-p[a+1],w=p[c+2]-p[a+2];
                for(int j=i;j<i+9;j+=3) {
                    int k=f[j]*3;
                    n[k]+=y*w-z*v;
                    n[k+1]+=z*u-x*w;
                    n[k+2]+=x*v-y*u;
                }
            }
            for(int[] pair:seams) for(int j=0;j<3;j++)
                n[pair[0]*3+j]=n[pair[1]*3+j]+=n[pair[0]*3+j];
            for(int i=0;i<n.length;i+=3) {
                double len=sqrt(n[i]*n[i]+n[i+1]*n[i+1]+n[i+2]*n[i+2]);
                if(len==0) n[i+1]=-1;
                else for(int j=i;j<i+3;j++) n[j]/=len;
            }
            mesh.getNormals().setAll(n);
        }

        MeshView view(PhongMaterial material) {
            if(mesh.getNormals().size()==0) smooth();
            MeshView v = new MeshView(mesh);
            v.setMaterial(material);
            return v;
        }
    }

    static void lathe(Mesh m,double... profile) {
        int[] prev=null;
        for (int p=0;p<profile.length;p+=2) {
            int[] row=new int[96];
            for (int i=0;i<96;i++) {
                double a=TAU*i/96;
                row[i]=m.point(profile[p]*cos(a),profile[p+1],profile[p]*sin(a),.5+profile[p]*cos(a),.5+profile[p]*sin(a));
            }
            if (prev!=null) m.join(prev,row);
            prev=row;
        }
    }

    // Fan from each recessed socket to two shared axes and a quarter of the rim.
    private static void quadrant(Mesh m,int q) {
        double c=cos(q*PI/2), s=sin(q*PI/2);
        int[] prev=null;
        for (int ring=0;ring<=4;ring++) {
            int[] row=new int[48];
            for (int i=0;i<48;i++) {
                if (ring==0 && i>0) { row[i]=row[0]; continue; }
                double x=i<24?.388*cos(i*PI/48):i<36?0:.388*(i-36)/12;
                double z=i<24?.388*sin(i*PI/48):i<36?.388*(36-i)/12:0;
                double d=hypot(x-OFFSET,z-OFFSET);
                double f=switch(ring) {case 0 -> 0; case 1 -> .061/d; case 2 -> .073/d; case 3 -> .72; default -> 1;};
                x=OFFSET+(x-OFFSET)*f;
                z=OFFSET+(z-OFFSET)*f;
                double y=ring<2?0:-.015+.018*(x*x+z*z)/(.388*.388);
                double u=x*c-z*s, v=x*s+z*c;
                row[i]=m.point(u,y,v,.5+u/.8,.5-v/.8);
            }
            if (prev!=null) m.join(prev,row);
            prev=row;
        }
    }


    private static final class Terrain {
        final Mesh cliff=new Mesh(), moss=new Mesh(), roots=new Mesh(), spray=new Mesh();
        final Mesh[] chips={new Mesh(),new Mesh(),new Mesh()};
        static final double LANDING = .435; // Reserve room for mist and sway at +32 degrees.
        final double spring;
        final int seed;

        Terrain(PlayerColor color) {
            seed=17+color.ordinal()*37;
            spring=color==PlayerColor.GREEN || color==PlayerColor.RED ? -.88 : -2.28;
            Random rng=new Random(seed);
            spire(cliff,0,.068,0,.366,.65,104,50,seed);
            for(int i=0;i<2;i++) {
                double a=(i==0?-2.55:-.42)+rng.nextDouble()*.33;
                spire(cliff,.267*cos(a),.092,.267*sin(a),.124,.34+.15*rng.nextDouble(),24,17,seed+5+i);
            }
            for(int i=0;i<3;i++)
                spire(chips[i],0,0,0,.045-.008*i,.104-.019*i,14,9,seed+10+i);
            cap();
            for(int i=0;i<12;i++) {
                double a=-.2-2.8*rng.nextDouble();
                if(abs(a-spring)<.14) a+=.32;
                root(a,.13+.28*rng.nextDouble(),rng.nextDouble()*7);
            }
            for(int i=0;i<6;i++) {
                double x=.46*cos(spring)+(rng.nextDouble()-.5)*.10;
                double y=LANDING-.018+.012*rng.nextDouble(),z=.46*sin(spring)-.023-.004*i;
                double r=.048+.033*rng.nextDouble();
                int b=spray.point(x-r,y-r*.65,z,0,0);
                spray.point(x+r,y-r*.65,z,1,0);
                spray.point(x+r,y+r*.65,z,1,1);
                spray.point(x-r,y+r*.65,z,0,1);
                spray.face(b,b+2,b+1);
                spray.face(b,b+3,b+2);
            }
        }

        void spire(Mesh m,double x,double y,double z,double radius,double height,int n,int rows,int key) {
            int[] prev=null;
            int top=m.point(x,y-height*.025,z,.5,0);
            for(int j=0;j<rows;j++) {
                double d=(double)j/rows;
                int[] row=new int[n+1];
                for(int i=0;i<=n;i++) {
                    double u=(double)i/n, a=TAU*u;
                    double warp=IslandTextures.noise(u*8,d*4+key,8);
                    double h=d+.032*warp+.011*sin(5*a+key+d*7);
                    double f=0,weight=.55;
                    for(int k=1;k<=8;k*=2,weight*=.51)
                        f+=weight*IslandTextures.noise(u*8*k,h*6*k+key,8*k);
                    double ridge=abs(IslandTextures.noise(u*24+warp*.4,h*3+key,24));
                    double ledge=.065*tanh(3*sin(h*28+key))+.026*sin(h*67);
                    double width=pow(1-d,.69)*(1+.31*f+.18*(ridge-.37)+ledge);
                    if(j<3) width=(n==14?.38:.86)*(1-j/3.)+width*j/3;
                    double r=radius*width;
                    double px=x+r*cos(a)+radius*d*(.19*sin(key+2*d)+.07*sin(d*9));
                    double pz=z+r*sin(a)+radius*.15*d*cos(key);
                    row[i]=m.point(px,y+height*(d+min(d,1-d)*.105*f),pz,u,.01+.97*d);
                }
                if(prev==null) for(int i=0;i<n;i++) m.face(top,row[i],row[i+1]);
                m.strip(prev,row);
                prev=row;
            }
            int tip=m.point(x+radius*(.19*sin(key+2)+.07*sin(9)),y+height,z+radius*.15*cos(key),.5,.99);
            for(int i=0;i<n;i++) m.face(prev[i],tip,prev[i+1]);
        }

        void cap() {
            int[] prev=null;
            for(int j=0;j<=4;j++) {
                int[] row=new int[193];
                for(int i=0;i<=192;i++) {
                    double u=i/192.,a=TAU*u;
                    double f=IslandTextures.noise(u*19,seed,19)+.48*IslandTextures.noise(u*79,seed,79);
                    double gap=max(0,1-abs(atan2(sin(a-spring),cos(a-spring)))*8);
                    double lush=max(.04,.5+.48*f)*(1-gap);
                    double r=.369+.026*j-.0065*j*j+.02*lush;
                    double y=.058+.008*f+.028*gap+switch(j) {
                        case 0 -> -.046*lush;
                        case 1 -> -.043*lush;
                        case 2 -> 0;
                        case 3 -> .036*lush;
                        default -> .085*lush;
                    };
                    row[i]=moss.point(r*cos(a),y,r*sin(a),u,j*.246+.005);
                }
                moss.strip(prev,row);
                prev=row;
            }
        }

        void root(double a,double length,double phase) {
            int[] prev=null;
            for(int j=0;j<=10;j++) {
                int[] row=new int[5];
                double d=j*.1,r=.0047*(1.03-d),s=.393-.048*d+.008*sin(phase+d*9);
                for(int i=0;i<5;i++)
                    row[i]=roots.point(s*cos(a)+.01*sin(phase+d*7)+r*cos(TAU*i/5),
                        .074+length*d,s*sin(a)+r*sin(TAU*i/5),i/5.,d);
                if(prev!=null) roots.join(prev,row);
                prev=row;
            }
        }

        Mesh falls() {
            Mesh m=new Mesh();
            int[] prev=null;
            for(int j=0;j<=18;j++) {
                double d=j/18.,r=.37+.09*(1-exp(-9*d));
                int[] row=new int[9];
                for(int i=0;i<=8;i++) {
                    double u=i/8.,a=spring+(u-.5)*(.17-.065*sin(d*PI))+.011*sin(d*7);
                    double width=r+.003*sin(i*4+d*11);
                    row[i]=m.point(width*cos(a),.067+(LANDING-.067)*d+.006*sin(i*7)*pow(d,10),width*sin(a),.003+.994*u,d);
                    if(prev!=null && i>0) {
                        m.face(prev[i-1],row[i-1],row[i]);
                        m.face(prev[i-1],row[i],prev[i]);
                    }
                }
                prev=row;
            }
            return m;
        }
    }

    private static Color tint(Color c,boolean seated) {
        return seated?c:c.interpolate(c.grayscale(),.86);
    }

    /** {@code image} at {@code share} of its brightness, as the light a surface gives by itself. */
    static Image glow(Image image, double share) {
        Canvas c=new Canvas(512,512);
        var g=c.getGraphicsContext2D();
        g.setFill(Color.BLACK);
        g.fillRect(0,0,512,512);
        g.setGlobalAlpha(share);
        g.drawImage(image,0,0,512,512);
        return c.snapshot(null,null);
    }

    private static Image inlay(Key k,Color gem,Color gold,Image stone) {
        Color face=hex(k.night?"ded9ce":"fff8e7");
        Color shade=hex(k.night?"80786e":"b69c81");
        Canvas canvas=new Canvas(1024,1024);
        var g=canvas.getGraphicsContext2D();
        g.drawImage(stone,0,0);
        g.scale(2,2);
        g.translate(256,256);
        Color dark=k.night?hex("263951"):hex("896343");
        for(double r:new double[]{216,232,242}) {
            g.setLineWidth(r==232?7:2);
            g.setStroke(r==232?gem:gold);
            g.strokeOval(-r,-r,2*r,2*r);
        }
        for(int i=0;i<32;i++) {
            g.rotate(11.25);
            polygon(g,gold,0,225,4,232,0,239,-4,232);
        }
        for(int i=0;i<k.homes;i++) {
            int r=59+i*6;
            g.setStroke(dark);
            g.setLineWidth(1.8);
            g.strokeOval(-r,-r,r*2,r*2);
            g.setStroke(CREAM);
            g.setLineWidth(1);
            g.strokeOval(-r,-r+1.6,r*2,r*2);
        }
        disk(g,0,0,53,dark);
        disk(g,0,0,51,gold);
        disk(g,0,0,46,gradient(0,0,.6,1,gem.darker(),gem,gem.brighter()));
        mark(g,k.color,33,gold);
        mark(g,k.color,27,CREAM);
        for(int i=0;i<4;i++) {
            g.rotate(90);
            double p=OFFSET*640;
            disk(g,p,p,53,dark);
            disk(g,p,p,51,gold);
            disk(g,p,p,48,gem);
            disk(g,p,p,44,gradient(0,0,0,1,dark,shade,face));
            disk(g,p,p,39,gradient(0,0,.15,1,shade,face));
        }
        return canvas.snapshot(null,null);
    }
}
