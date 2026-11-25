package Model;

/**
 * One die. The step die is rolled on every level; Medium adds the Boost die and Hard the UltraBoost die (FR-09).
 * Tests swap in their own die to get the results they need (NFR-10).
 */
public interface Die {

    int roll();

    int faces();
}
