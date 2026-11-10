package Model;

/**
 * A die. The step die is the only one in iteration 1; Boost and UltraBoost come with the other levels.
 * Tests swap in their own die to get the results they need (NFR-10).
 */
public interface Die {

    int roll();

    int faces();
}
