package Model;

/** Hard: the step die plus the UltraBoost die, 1 to 6 (FR-09). */
public class UltraBoostDice extends MultiplierDice {

    public static final int FACES = 6;

    public UltraBoostDice(Die stepDie, Die ultraBoostDie) {
        super(stepDie, ultraBoostDie, FACES);
    }

    @Override
    public String multiplierName() {
        return "UltraBoost";
    }
}
