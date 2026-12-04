package Model;

/** Medium: the step die plus the Boost die, 1 to 3 (FR-09). */
public class BoostDice extends MultiplierDice {

    public static final int FACES = 3;

    public BoostDice(Die stepDie, Die boostDie) {
        super(stepDie, boostDie, FACES);
    }

    @Override
    public String multiplierName() {
        return "Boost";
    }
}
