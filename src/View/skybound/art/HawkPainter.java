package View.skybound.art;

import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.WritableImage;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.geometry.Rectangle2D;
import java.util.function.Consumer;

import static View.skybound.art.SkyboundArt.*;
import static java.lang.Math.*;

/** Articulated dorsal study. Only the transforms and lighting change during flight. */
final class HawkPainter {
    private static final Color QUILL = hex("231D22"), UMBER = hex("492B21"), RED = hex("934221"),
            OCHRE = hex("BD713A"), BUFF = hex("E6B675"), IVORY = hex("FFE6B4");

    // Each part has extra space for a soft silhouette. Cache at twice design resolution.
    private static final class Part {
        final int x, y, w, h;
        final Image base, near, far, dark, light;

        Part(int x, int y, int w, int h, int wing, Consumer<GraphicsContext> paint) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            Canvas canvas = new Canvas(w * 2, h * 2);
            GraphicsContext g = canvas.getGraphicsContext2D();
            g.scale(2, 2);
            g.translate(-x, -y);
            paint.accept(g);
            SnapshotParameters options = new SnapshotParameters();
            options.setFill(Color.TRANSPARENT);
            options.setViewport(new Rectangle2D(0, 0, w * 2, h * 2));
            base = canvas.snapshot(options, null);
            int[] pixels = new int[w * h * 4];
            base.getPixelReader().getPixels(0,0,2*w,2*h,PixelFormat.getIntArgbInstance(),pixels,0,2*w);
            dark = wing == 0 ? null : tint(pixels, .48, 0);
            light = wing == 0 ? null : tint(pixels, .82, 46);

            // Feather the two shadow masks across the wrist instead of doubling their density.
            int[] mask = new int[w*h];
            for (int i=0; i<mask.length; i++) {
                double weight = wing == 0 ? 1 : min(1,max(0,.5 + wing * (x + i%w - 73) / 28.));
                mask[i] = (int) ((pixels[4*w*(i/w) + 2*(i%w)] >>> 24) * weight);
            }
            near = shadow(mask.clone(), 2);
            far = shadow(mask, 7);
        }

        private Image tint(int[] pixels, double gain, int bias) {
            int[] result = new int[pixels.length];
            for (int i=0; i<pixels.length; i++) {
                int rgb = pixels[i];
                int color = rgb & 0xff000000;
                for (int shift=0; shift<=16; shift+=8)
                    color |= (int) (((rgb >>> shift) & 255) * gain + bias) << shift;
                result[i] = color;
            }
            WritableImage image = new WritableImage(2*w,2*h);
            image.getPixelWriter().setPixels(0,0,2*w,2*h,PixelFormat.getIntArgbInstance(),result,0,2*w);
            return image;
        }

        // Two separable box filters approximate a soft penumbra at design resolution.
        private Image shadow(int[] alpha, int radius) {
            int[] temp = new int[alpha.length];
            for (int pass=0; pass<2; pass++) {
                blur(alpha,temp,w,h,radius);
                blur(temp,alpha,h,w,radius);
            }
            for (int i=0; i<alpha.length; i++) alpha[i] = (alpha[i] << 24) | 0x061124;
            WritableImage image = new WritableImage(w,h);
            image.getPixelWriter().setPixels(0,0,w,h,PixelFormat.getIntArgbInstance(),alpha,0,w);
            return image;
        }

        private static void blur(int[] src, int[] dst, int width, int height, int radius) {
            for (int row=0; row<height; row++) {
                int sum = 0;
                for (int i=-radius; i<width; i++) {
                    if (i+radius < width) sum += src[row*width+i+radius];
                    if (i > radius) sum -= src[row*width+i-radius-1];
                    if (i >= 0) dst[i*height+row] = sum / (2*radius+1);
                }
            }
        }

        void draw(GraphicsContext g, boolean shade, double amount) {
            g.drawImage(shade ? (amount > .5 ? far : near) : base, x, y, w, h);
            if (shade) return;
            if (amount == 0) return;
            double alpha = g.getGlobalAlpha();
            g.setGlobalAlpha(alpha * abs(amount));
            g.drawImage(amount < 0 ? dark : light, x, y, w, h);
            g.setGlobalAlpha(alpha);
        }
    }

    private static final Part ARM = new Part(-16,-49,129,108,-1,HawkPainter::arm);
    private static final Part HAND = new Part(38,-62,135,119,1,HawkPainter::hand);
    private static final Part BODY = new Part(-36,-44,72,102,0,HawkPainter::body);
    private static final Part TAIL = new Part(-46,-4,92,96,0,HawkPainter::tail);
    private static final Part HEAD = new Part(-30,-38,60,70,0,HawkPainter::head);
    private static final Part FEET = new Part(-43,-25,86,58,0,HawkPainter::feet);

    /** Trigger static part construction during board setup, before the first animation pulse. */
    static void prepare() {
        // Class initialization builds the six shared parts exactly once on the FX thread.
    }

    static void paint(GraphicsContext g, ArtKit.HawkPose p) {
        if (p.scale() <= 0 || p.alpha() <= 0) return;
        double offset = 3 + 74 * p.altitude();
        local(g, offset, offset * 1.32, 1);
        double opacity = .27 - .18 * p.altitude();
        double mix = p.altitude();
        if (mix < 1) render(g, p, true, opacity * (1 - mix), 0);
        if (mix > 0) render(g, p, true, opacity * mix, 1);
        g.restore();
        render(g, p, false, 1, 0);
    }

    static void bird(GraphicsContext g, double x, double y, double scale, double heading, double phase,
                     double alpha, boolean shadow) {
        render(g, new ArtKit.HawkPose(x,y,scale,heading,phase,0,0,false,0,0,alpha), shadow, shadow ? .45 : 1, 0);
    }

    private static void render(GraphicsContext g, ArtKit.HawkPose p, boolean shade, double opacity, double blur) {
        double height = shade ? p.altitude() : 0;
        local(g, p.x(), p.y(), p.scale() * (1 + .2 * height));
        g.rotate(toDegrees(p.heading()) + 90);
        g.setGlobalAlpha(g.getGlobalAlpha() * p.alpha() * opacity);
        double fold = p.perched() ? 1 : p.fold();
        double bank = p.bank() * (1 - fold);
        if (p.perched()) FEET.draw(g, shade, blur);
        g.save();
        g.rotate(6 * bank);
        g.scale(1 - .48 * fold, 1 - .18 * fold);
        TAIL.draw(g, shade, blur);
        g.restore();
        // Phase modulation compresses the power stroke. The hand trails the wrist.
        double t = 2 * PI * (p.wingPhase() - .25);
        double beat = t + .36 * sin(t);
        double lift = sin(beat) * (1 - fold);
        double reach = (1 - cos(beat)) * .5 * (1 - fold);
        for (int side = -1; side <= 1; side += 2) {
            double down = side * bank;
            double light = -.72 * down - .09 * side - .15 * reach;
            g.save();
            g.scale(side, 1);
            g.translate(5 + 5 * fold, -14 * fold);
            g.rotate(88 * fold + 10 * lift);
            g.scale((1 - .32 * reach - .19 * max(0, down) - .12 * down) * (1 - .57 * fold),
                    1 - .69 * fold);
            g.save();
            g.translate(70, -12);
            g.rotate(22 * lift + 15 * reach + 22 * fold);
            g.transform(1, .09 * lift, 0, 1, 0, 0);
            g.scale(1 - .32 * reach - .17 * fold, 1 - .22 * reach);
            g.translate(-70, 12);
            HAND.draw(g, shade, shade ? blur : light);
            g.restore();
            ARM.draw(g, shade, shade ? blur : light);
            g.restore();
        }
        g.rotate(7 * bank);
        g.scale(1 - .13 * abs(bank), p.perched() ? .84 : 1);
        BODY.draw(g, shade, blur);
        g.translate(0, -25);
        g.rotate(50 * p.headTurn() - 5 * bank);
        HEAD.draw(g, shade, blur);
        g.restore();
    }

    // The local y axis follows the shaft. A pale outer vane curls over a darker neighbour.
    private static void plume(GraphicsContext g, double x, double y, double u, double v,
                              double width, Color root, Color mid, Color tip, double bend) {
        double length = hypot(u - x, v - y);
        local(g, x, y, 1);
        g.rotate(toDegrees(atan2(x - u, v - y)));
        g.scale(width, length);
        g.beginPath();
        g.moveTo(0, 0);
        g.bezierCurveTo(-.65,.16,-.61 + bend,.73,-.24,.94);
        g.quadraticCurveTo(-.09,1.01,.03,1);
        g.bezierCurveTo(.57,.94,.63 + bend,.35,0,0);
        g.setFill(gradient(.14,0,.65,1,root,mid,tip,tip.interpolate(IVORY,.38)));
        g.fill();
        g.beginPath();
        g.moveTo(0,0);
        g.quadraticCurveTo(bend * .6,.53,.03,1);
        g.bezierCurveTo(.57,.94,.63 + bend,.35,0,0);
        g.setFill(fade(QUILL,.31));
        g.fill();
        if (length > 35) {
            g.setStroke(fade(IVORY,.19));
            g.setLineWidth(.013);
            for (int i=0; i<6; i++) {
                double at = .53 + .047*i;
                g.strokeLine(bend*.35,at,-.29 + bend*.34,at+.072);
            }
        }
        g.setStroke(fade(IVORY,.46));
        g.setLineWidth(.029);
        g.beginPath();
        g.moveTo(-.05,.17);
        g.quadraticCurveTo(bend * .6,.53,.02,.92);
        g.stroke();
        g.restore();
    }

    private static void hand(GraphicsContext g) {
        int[] xs = {133,148,153,148,140,131,123,114,104,94};
        int[] ys = {-46,-30,-13,4,18,28,30,33,34,35};
        for (int i = 9; i >= 0; i--) {
            plume(g,55,-18 + i * 1.8,xs[i],ys[i],i < 6 ? 15.8 : 22,
                    RED,hex("614238"),QUILL,.45);
        }
        for (int row = 1; row >= 0; row--) {
            for (int i = 8; i >= 0; i--) {
                double f = .48 + .2 * row;
                plume(g,64,-24 + i * 2,65 + (xs[i] - 65) * f,-21 + (ys[i] + 21) * f,
                        13,UMBER,row == 0 ? OCHRE : RED,UMBER,.2);
            }
        }
    }

    private static void arm(GraphicsContext g) {
        for (int i = 10; i >= 0; i--) {
            double x = 6 + 6.2 * i;
            plume(g,x,-13,x * 1.31,29 + 9 * sin(.26 * i),21,RED,hex("725044"),QUILL,.09);
        }
        g.beginPath();
        g.moveTo(0,-19);
        g.bezierCurveTo(25,-14,55,-35,75,-26);
        g.quadraticCurveTo(87,-24,94,3);
        g.bezierCurveTo(67,21,21,21,0,12);
        g.setFill(gradient(0,0,.3,1,BUFF,RED,UMBER));
        g.fill();
        for (int row = 3; row >= 0; row--) {
            for (int i = 10; i >= 0; i--) {
                double x = 3 + 6.8 * i + row % 2 * 3;
                double y = -17 - 8 * sin(x * .025) + row * 7;
                plume(g,x,y,x + 3 + x * .21,y + 13 + row * 2 + 3 * sin(i * .42) + 1.3 * cos(i * 4.2 + row),
                        13,UMBER,row == 0 ? OCHRE : row == 1 ? RED : UMBER,row == 0 ? RED : UMBER,-.18);
            }
        }
        g.setStroke(fade(IVORY,.72));
        g.setLineWidth(1.3);
        g.beginPath();
        g.moveTo(0,-19);
        g.bezierCurveTo(25,-14,55,-35,75,-26);
        g.stroke();
    }

    private static void tail(GraphicsContext g) {
        for (int i = -5; i <= 5; i++) {
            local(g,0,14,1);
            g.rotate(i * 5.3);
            double len = 60 - .22 * i * i;
            plume(g,0,0,0,len,13,UMBER,RED,OCHRE,0);
            g.setStroke(fade(BUFF,.78));
            g.setLineWidth(.65);
            g.strokeLine(0,9,0,len-1);
            polygon(g,QUILL,-4,len-12,4,len-12,3,len-5,-3,len-5);
            polygon(g,fade(UMBER,.72),-5,len-18,5,len-18,5,len-16,-5,len-16);
            g.restore();
        }
        for (int i=-5; i<=5; i++) {
            local(g,0,14,1);
            g.rotate(i*5.3);
            double end = 60 - .22*i*i;
            polygon(g,fade(UMBER,.65),0,4,2,end-13,0,end-2);
            polygon(g,fade(IVORY,.68),0,8,-.7,end-12,0,end-3);
            g.restore();
        }
    }

    private static void body(GraphicsContext g) {
        g.setFill(gradient(0,0,1,.3,BUFF,RED,UMBER,QUILL));
        g.fillOval(-16,-24,32,59);
        for (int row = 5; row >= 0; row--) {
            for (int i = -2; i <= 2; i++) {
                double x = i * (6 - row * .34);
                double y = -22 + row * 7;
                plume(g,x,y,x * (row < 2 ? 1.38 : .78),y + 20 - abs(i) * 2,12,
                        UMBER,i < 0 ? OCHRE : RED,UMBER,-i * .11);
            }
        }
    }

    private static void head(GraphicsContext g) {
        g.setFill(gradient(0,0,.8,.4,BUFF,OCHRE,UMBER,QUILL));
        g.fillOval(-12,-12,24,30);
        for (int i = -3; i <= 3; i++)
            plume(g,i * 2,-6,i * 4,21 - abs(i) * 2,8,UMBER,BUFF,RED,0);
        for (int side = -1; side <= 1; side += 2) {
            g.save();
            g.scale(side,1);
            polygon(g,IVORY,4,-9,11,-4,12,9,6,3);
            polygon(g,QUILL,4,-8,11,-6,12,4,6,0);
            disk(g,8,-4,2.6,QUILL);
            disk(g,8,-4,1.8,hex("ED9925"));
            disk(g,8,-4,1.2,QUILL);
            disk(g,7.6,-4.6,.49,WHITE);
            polygon(g,BUFF,3,-6,10,-10,12,-6,8,-7);
            g.restore();
        }
        plume(g,0,-15,0,9,17,RED,OCHRE,UMBER,0);
        g.beginPath();
        g.moveTo(-5,-9);
        g.bezierCurveTo(-6,-18,0,-25,4,-19);
        g.quadraticCurveTo(2,-20,5,-10);
        g.quadraticCurveTo(0,-6,-5,-9);
        g.setFill(gradient(.3,1,.45,.05,BUFF,hex("D38B24"),QUILL,QUILL));
        g.fill();
        polygon(g,IVORY,-3,-12,0,-19,-1,-12);
        disk(g,2,-12,.8,UMBER);
    }

    private static void feet(GraphicsContext g) {
        for (int side = -1; side <= 1; side += 2) {
            g.save();
            g.scale(side,1);
            g.setStroke(OCHRE);
            g.setLineWidth(6);
            g.strokeLine(10,12,20,4);
            for (int i = -1; i <= 1; i++) {
                double x = 21 + i * 5;
                g.setLineWidth(3);
                g.setStroke(hex("E3A134"));
                g.strokeLine(20,5,x,-3 + i);
                polygon(g,QUILL,x-1.6,-3+i,x+1.6,-3+i,x-1,-8+i);
            }
            g.restore();
        }
    }
}
