package View.skybound.app;

import Model.BoostDice;
import Model.DiceRoll;
import Model.StepDie;
import View.skybound.art.ArtKit;
import View.skybound.art.DieShape;
import View.skybound.art.DieSkins;
import View.skybound.art.Look;
import javafx.application.ConditionalFeature;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.geometry.Point3D;
import javafx.scene.AmbientLight;
import javafx.scene.Group;
import javafx.scene.PerspectiveCamera;
import javafx.scene.PointLight;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SubScene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.transform.Affine;

import java.util.function.DoubleConsumer;

/**
 * The step die (ivory) and the multiplier die (navy and gold), or both in a bought style, in a small 3D scene
 * over the turn card. The scene is larger than the dice's place in the card, so a throw is never cut off. Nothing is redrawn while the dice rest.
 * On a computer without 3D graphics the dice are painted flat instead.
 */
final class DiceStage3D extends Pane {

    /** How steeply the viewer looks down on the table, in degrees. */
    private static final double LOOK = 57;
    /** The second die lands a moment after the first, as a share of the throw. */
    private static final double LATER = 0.08;
    private static final double[] YAW = {0.3, -0.24};

    private static final class Die {
        final MeshView mesh;
        final Affine place = new Affine();
        final Ellipse shadow = new Ellipse();
        final double yaw;
        DiceThrow roll;
        DiceThrow.Pose pose;
        double centre;

        Die(TriangleMesh shape, double yaw) {
            this.mesh = new MeshView(shape);
            this.yaw = yaw;
            mesh.getTransforms().add(place);
            shadow.setFill(new RadialGradient(0, 0, 0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE,
                    new Stop(0, Color.web("#061124", 0.5)), new Stop(0.55, Color.web("#061124", 0.3)),
                    new Stop(1, Color.web("#061124", 0))));
            shadow.setManaged(false);
        }
    }

    /** The style on the dice, and the one that waits until no throw is on screen. */
    static final class Worn {
        private Look.Style now = Look.Style.PLAIN;
        private Look.Style next = Look.Style.PLAIN;

        /** Asks for a style; true when it is put on at once. */
        boolean ask(Look.Style style, boolean throwShown) {
            next = style;
            if (throwShown || now == next) {
                return false;
            }
            now = next;
            return true;
        }

        /** The dice are about to change anyway: puts on what was asked for last. */
        Look.Style change() {
            now = next;
            return now;
        }

        Look.Style now() {
            return now;
        }
    }

    private final Worn worn = new Worn();
    private final SubScene scene;
    private final Die[] dice;
    private final PointLight key = new PointLight(Color.gray(0.48));
    /** From low in front, so the near faces keep their colour. */
    private final PointLight fill = new PointLight(Color.gray(0.3));
    private final ArtKit art;
    /** The painted dice, or null when the computer draws 3D. */
    private final Canvas flat = Platform.isSupported(ConditionalFeature.SCENE3D) ? null : new Canvas();
    private DiceRoll shown;
    private int sides = 6;
    private long throwsSoFar;
    private double edge = 60;
    private double last;

    DiceStage3D(ArtKit art) {
        this.art = art;
        if (flat == null) {
            DieSkins.prepare();
        }
        TriangleMesh shape = new DieShape().mesh();
        dice = new Die[]{new Die(shape, YAW[0]), new Die(shape, YAW[1])};
        Group root = new Group(new AmbientLight(Color.gray(0.52)), key, fill, dice[0].mesh, dice[1].mesh);
        scene = new SubScene(root, 10, 10, true, SceneAntialiasing.BALANCED);
        scene.setFill(Color.TRANSPARENT);
        scene.setCamera(new PerspectiveCamera(false));
        scene.setManaged(false);
        if (flat == null) {
            getChildren().addAll(dice[0].shadow, dice[1].shadow, scene);
        } else {
            getChildren().add(flat);
        }
        setMouseTransparent(true);
        for (Die d : dice) {
            d.roll = new DiceThrow(1, 6, 0, d.yaw);
        }
        clear();
        showDice(false);
    }

    /** One die on Easy, two on Medium and Hard. */
    void showDice(boolean two) {
        dice[1].mesh.setVisible(two);
        dice[1].shadow.setVisible(two);
        dice[0].centre = two ? -0.78 : 0;
        dice[1].centre = 0.78;
        place(1);
    }

    /** Puts the scene around ({@code cx}, {@code cy}), the middle of the dice's place, with dice this large. */
    void fit(double cx, double cy, double width, double dieEdge) {
        double h = dieEdge * 3.4;
        resizeRelocate(cx - width / 2, cy - h / 2, width, h);
        if (scene.getWidth() != width || scene.getHeight() != h || edge != dieEdge) {
            edge = dieEdge;
            scene.setWidth(width);
            scene.setHeight(h);
            key.setTranslateX(width / 2 - edge * 5);
            key.setTranslateY(h / 2 - edge * 8);
            key.setTranslateZ(-edge * 9);
            fill.setTranslateX(width / 2 + edge * 3);
            fill.setTranslateY(h / 2 + edge * 5);
            fill.setTranslateZ(-edge * 9);
            place(last);
        }
    }

    /**
     * The style of the dice of whoever rolls next. A throw on screen keeps its look to the end: the style then comes
     * with the next {@link #clear} or {@link #start}.
     */
    void setStyle(Look.Style style) {
        if (worn.ask(style, shown != null)) {
            clear();
        }
    }

    DiceRoll shown() {
        return shown;
    }

    /** Blank faces until the next roll. */
    void clear() {
        shown = null;
        worn.change();
        if (flat == null) {
            DieSkins skins = DieSkins.of(worn.now());
            dice[0].mesh.setMaterial(skins.stepBlank);
            dice[1].mesh.setMaterial(skins.multiplierBlank);
        }
        place(1);
    }

    /** Takes the model's roll; {@link #place} then shows the throw. */
    void start(DiceRoll roll, int multiplierFaces) {
        throwsSoFar++;
        shown = roll;
        sides = roll.hasMultiplier() ? multiplierFaces : 6;
        dice[0].roll = new DiceThrow(roll.step(), StepDie.FACES, throwsSoFar * 31, dice[0].yaw);
        Look.Style style = worn.change();
        DieSkins skins = flat == null ? DieSkins.of(style) : null;
        if (skins != null) {
            dice[0].mesh.setMaterial(skins.step);
        }
        if (roll.hasMultiplier()) {
            dice[1].roll = new DiceThrow(roll.multiplier(), multiplierFaces, throwsSoFar * 31 + 7, dice[1].yaw);
            if (skins != null) {
                dice[1].mesh.setMaterial(multiplierFaces == BoostDice.FACES ? skins.boost : skins.ultra);
            }
        }
    }

    /** Shows the throw at {@code u}: 0 is thrown, 1 is at rest. */
    void place(double u) {
        last = u;
        if (flat != null) {
            paintFlat(u);
            return;
        }
        double half = edge / 2;
        for (int i = 0; i < dice.length; i++) {
            Die d = dice[i];
            if (!d.mesh.isVisible()) {
                continue;
            }
            d.pose = d.roll.at(own(i, u));
            // the table: x to the right, y down, z away; then tipped toward the viewer around the middle of the scene
            Affine a = new Affine();
            a.appendTranslation(scene.getWidth() / 2, scene.getHeight() / 2, 0);
            a.appendRotation(LOOK, Point3D.ZERO, new Point3D(1, 0, 0));
            a.appendTranslation((d.centre * 2 + d.pose.x()) * half, (1 - d.pose.height()) * half, d.pose.z() * half);
            Point3D floor = a.transform(0, d.pose.height() * half, 0);
            a.append(turn(d.pose));
            a.appendScale(half, half, half);
            d.place.setToTransform(a);
            Point2D at = IslandStage3D.project(floor, scene.getWidth(), scene.getHeight());
            // higher over the table, the shadow is wider and fainter
            double up = Math.max(0, d.pose.height() - 1);
            double r = half * (1.62 + 0.25 * up);
            d.shadow.setCenterX(at.getX() + half * (0.12 + 0.2 * up));
            d.shadow.setCenterY(at.getY() + half * 0.1);
            d.shadow.setRadiusX(r);
            d.shadow.setRadiusY(r * Math.sin(Math.toRadians(LOOK)));
            d.shadow.setOpacity(1 / (1 + 0.7 * up));
        }
    }

    /** The faces turn over during the throw; the last part of it already shows the model's roll. */
    private void paintFlat(double u) {
        flat.setWidth(getWidth());
        flat.setHeight(getHeight());
        GraphicsContext g = flat.getGraphicsContext2D();
        g.clearRect(0, 0, getWidth(), getHeight());
        double tumble = 1 - Ease.LIFT.at(u);
        double angle = Math.sin(u * 9) * 0.5 * tumble;
        int turned = (int) (u * 16);
        for (int i = 0; i < dice.length; i++) {
            if (!dice[i].mesh.isVisible()) {
                continue;
            }
            int faces = i == 0 ? StepDie.FACES : sides;
            int value = shown == null ? 0 : u < 0.82 ? 1 + (turned * 5 + 2 + i) % faces
                    : i == 0 ? shown.step() : shown.multiplier();
            art.paintDie(g, getWidth() / 2 + dice[i].centre * edge, getHeight() / 2, edge, value, faces, tumble,
                    i == 0 ? angle : -angle, i == 1, worn.now());
        }
    }

    /** Calls {@code sound} with the force of every table contact between two moments of the throw. */
    void contacts(double from, double to, DoubleConsumer sound) {
        for (int i = 0; i < dice.length; i++) {
            if (!dice[i].mesh.isVisible()) {
                continue;
            }
            for (DiceThrow.Contact c : DiceThrow.CONTACTS) {
                if (own(i, from) < c.at() && own(i, to) >= c.at()) {
                    sound.accept(c.force());
                }
            }
        }
    }

    /** The dice's own time: the first one is down a little earlier, the second one starts a little later. */
    private static double own(int die, double u) {
        return Ease.clamp((u - die * LATER) / (1 - LATER));
    }

    /** The turn of a pose as a JavaFX transform. */
    static Affine turn(DiceThrow.Pose p) {
        double[] m = p.turn();
        return new Affine(m[0], m[1], m[2], 0, m[3], m[4], m[5], 0, m[6], m[7], m[8], 0);
    }
}
