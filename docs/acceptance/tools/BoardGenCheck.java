import Model.*;
import java.util.*;

/** FR-04 to FR-06 on the shipped jar: 2000 Easy boards from the real factory, no fixed seed. */
public class BoardGenCheck {
    public static void main(String[] a) {
        int pass = 0, fail = 0;
        Set<String> layouts = new HashSet<>();
        Set<String> starts = new HashSet<>();
        Set<String> arrows = new HashSet<>();
        for (int i = 0; i < 2000; i++) {
            Board b = BoardFactory.create(Difficulty.EASY);
            boolean ok = b.getTrackLength() == 52 && b.getTrack().size() == 52;
            int prot = 0, st = 0, ar = 0;
            StringBuilder key = new StringBuilder();
            for (Square s : b.getTrack()) {
                if (s.getType() == SquareType.PROTECTED) { prot++; key.append(s.getIndex()).append(','); }
                if (s.getType() == SquareType.START) st++;
                if (s.getType() == SquareType.ARROW) ar++;
            }
            ok &= prot == 4 && st == 4 && ar == 4;
            StringBuilder sk = new StringBuilder(), ak = new StringBuilder();
            for (PlayerColor c : PlayerColor.values()) {
                ok &= b.getLane(c).size() == 6;
                ok &= b.getStartSquare(c).getType() == SquareType.START && b.getArrowSquare(c).getType() == SquareType.ARROW;
                sk.append(b.getStartSquare(c).getIndex()).append(',');
                ak.append(b.getArrowSquare(c).getIndex()).append(',');
            }
            starts.add(sk.toString());
            arrows.add(ak.toString());
            layouts.add(key.toString());
            if (ok) pass++; else fail++;
        }
        System.out.println("boards ok " + pass + ", bad " + fail);
        System.out.println("start positions seen " + starts + "  arrow positions seen " + arrows);
        System.out.println("different protected layouts in 2000 boards: " + layouts.size());
        System.exit(fail == 0 && starts.size() == 1 && arrows.size() == 1 && layouts.size() > 1000 ? 0 : 1);
    }
}
