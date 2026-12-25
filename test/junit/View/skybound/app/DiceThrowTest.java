package View.skybound.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Model.BoostDice;
import Model.StepDie;
import Model.UltraBoostDice;
import View.skybound.art.DieShape;
import javafx.geometry.Point3D;
import javafx.scene.transform.Affine;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The 3D dice show the model's roll: checked from the mesh and the painted pips, without a window. */
class DiceThrowTest {

    private static final int PX = 64;
    private static final int[] DICE = {StepDie.FACES, BoostDice.FACES, UltraBoostDice.FACES};

    /** How many pips are painted on the face that points up when the die stands as {@code pose} says. */
    private static int pipsOnTop(DieShape shape, boolean[] pips, DiceThrow.Pose pose) {
        Affine a = DiceStage3D.turn(pose);
        int cell = -1;
        for (int i = 0; i < shape.faces.length; i += 9) {
            int n = shape.faces[i + 1] * 3;
            Point3D normal = a.deltaTransform(shape.normals[n], shape.normals[n + 1], shape.normals[n + 2]);
            if (normal.getY() > -0.999) {
                continue;
            }
            double u = 0;
            double v = 0;
            for (int k = 0; k < 3; k++) {
                u += shape.texCoords[shape.faces[i + 3 * k + 2] * 2] / 3;
                v += shape.texCoords[shape.faces[i + 3 * k + 2] * 2 + 1] / 3;
            }
            int c = (int) (u * DieShape.COLUMNS) + DieShape.COLUMNS * (int) (v * DieShape.ROWS);
            assertTrue(cell < 0 || cell == c, "one face on top");
            cell = c;
        }
        assertTrue(cell >= 0, "a face lies flat on top");
        return blobs(pips, cell);
    }

    /** Separate spots painted in one cell of the texture. */
    private static int blobs(boolean[] pips, int cell) {
        int w = PX * DieShape.COLUMNS;
        int x0 = cell % DieShape.COLUMNS * PX;
        int y0 = cell / DieShape.COLUMNS * PX;
        boolean[] seen = new boolean[pips.length];
        int count = 0;
        for (int y = y0; y < y0 + PX; y++) {
            for (int x = x0; x < x0 + PX; x++) {
                if (!pips[y * w + x] || seen[y * w + x]) {
                    continue;
                }
                count++;
                java.util.ArrayDeque<int[]> todo = new java.util.ArrayDeque<>();
                todo.add(new int[]{x, y});
                while (!todo.isEmpty()) {
                    int[] p = todo.pop();
                    if (p[0] < x0 || p[0] >= x0 + PX || p[1] < y0 || p[1] >= y0 + PX) {
                        continue;
                    }
                    int at = p[1] * w + p[0];
                    if (!pips[at] || seen[at]) {
                        continue;
                    }
                    seen[at] = true;
                    todo.add(new int[]{p[0] + 1, p[1]});
                    todo.add(new int[]{p[0] - 1, p[1]});
                    todo.add(new int[]{p[0], p[1] + 1});
                    todo.add(new int[]{p[0], p[1] - 1});
                }
            }
        }
        return count;
    }

    @Test
    @DisplayName("every die settles with the model's value painted on its top face")
    void topFaceIsTheRoll() {
        DieShape shape = new DieShape();
        for (int faces : DICE) {
            boolean[] pips = DieShape.pipMask(DieShape.values(faces), PX);
            for (int value = 1; value <= faces; value++) {
                for (int seed = 0; seed < 40; seed++) {
                    DiceThrow roll = new DiceThrow(value, faces, seed, 0.3);
                    assertEquals(value, pipsOnTop(shape, pips, roll.at(1)), faces + " faces, seed " + seed);
                    assertEquals(value, pipsOnTop(shape, pips, roll.at(7)), "stays after the end");
                }
            }
        }
    }

    @Test
    @DisplayName("the result is not on top when the throw starts")
    void noSpoiler() {
        DieShape shape = new DieShape();
        for (int faces : DICE) {
            boolean[] pips = DieShape.pipMask(DieShape.values(faces), PX);
            for (int value = 1; value <= faces; value++) {
                for (int seed = 0; seed < 8; seed++) {
                    assertNotEquals(value, pipsOnTop(shape, pips, new DiceThrow(value, faces, seed, 0.3).at(0)));
                }
            }
        }
    }

    @Test
    @DisplayName("a die never sinks into the table, lands on it, and rests flat where it started")
    void staysOnTheTable() {
        DiceThrow roll = new DiceThrow(5, 6, 3, 0.3);
        for (double u = 0; u <= 1; u += 0.002) {
            DiceThrow.Pose p = roll.at(u);
            double lowest = -9;
            for (int c = 0; c < 8; c++) {
                Point3D corner = DiceStage3D.turn(p).deltaTransform((c & 1) * 2 - 1, (c & 2) - 1, (c & 4) / 2.0 - 1);
                lowest = Math.max(lowest, corner.getY());
            }
            assertTrue(p.height() >= lowest - 1e-9, "under the table at " + u);
        }
        for (double end : new double[]{0, 1}) {
            assertEquals(1, roll.at(end).height(), 1e-9);
            assertEquals(0, roll.at(end).x(), 1e-9);
            assertEquals(0, roll.at(end).z(), 1e-9);
        }
        for (DiceThrow.Contact c : DiceThrow.CONTACTS) {
            assertEquals(0, DiceThrow.hop(c.at()), 1e-9, "a sound only when the die touches the table");
        }
    }

    @Test
    @DisplayName("no jump between two frames")
    void smooth() {
        DiceThrow roll = new DiceThrow(2, 6, 9, -0.3);
        DiceThrow.Pose a = roll.at(0);
        for (double u = 1 / 60.0; u <= 1; u += 1 / 60.0) {
            DiceThrow.Pose b = roll.at(u);
            assertTrue(Math.abs(a.height() - b.height()) < 0.7 && Math.abs(a.x() - b.x()) < 0.2
                    && Math.abs(a.z() - b.z()) < 0.35, "at " + u);
            a = b;
        }
    }

    @Test
    @DisplayName("opposite faces of the step die add up to 7, and Boost has each value twice")
    void values() {
        int[] step = DieShape.values(6);
        for (int f = 0; f < 6; f += 2) {
            assertEquals(7, step[f] + step[f + 1]);
        }
        int[] boost = DieShape.values(3).clone();
        java.util.Arrays.sort(boost);
        assertEquals("[1, 1, 2, 2, 3, 3]", java.util.Arrays.toString(boost));
    }

    @Test
    @DisplayName("every triangle of the die faces outward")
    void outward() {
        DieShape s = new DieShape();
        for (int i = 0; i < s.faces.length; i += 9) {
            Point3D[] p = new Point3D[3];
            for (int k = 0; k < 3; k++) {
                int at = s.faces[i + 3 * k] * 3;
                p[k] = new Point3D(s.points[at], s.points[at + 1], s.points[at + 2]);
            }
            Point3D n = p[1].subtract(p[0]).crossProduct(p[2].subtract(p[0]));
            assertTrue(n.dotProduct(p[0].add(p[1]).add(p[2])) > 0, "triangle " + i / 9);
        }
    }
}
