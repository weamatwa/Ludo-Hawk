package Analysis.flock;

/**
 * The four birds of the flock, from beginner to strongest. Each weighs the same few things differently; the Hawk also
 * looks one roll ahead.
 *
 * @param noise how far its judgement wanders (a beginner sometimes misses the best move)
 * @param accuracy its chance of answering a question right
 * @param capture weight of taking an opponent's piece
 * @param safety weight of avoiding danger and standing on safe squares
 * @param block weight of keeping two pieces together
 */
public enum Personality {
    SPARROW("Sparrow", "beginner", 18, 0.55, 8, 4, 0),
    FALCON("Falcon", "aggressive", 3, 0.60, 30, 3, 0),
    OWL("Owl", "defensive", 2, 0.85, 8, 18, 6),
    HAWK("The Hawk", "strongest", 0, 0.75, 14, 10, 3);

    private final String title;
    private final String style;
    final double noise;
    final double accuracy;
    final double capture;
    final double safety;
    final double block;

    Personality(String title, String style, double noise, double accuracy, double capture, double safety,
                double block) {
        this.title = title;
        this.style = style;
        this.noise = noise;
        this.accuracy = accuracy;
        this.capture = capture;
        this.safety = safety;
        this.block = block;
    }

    public String title() {
        return title;
    }

    public String style() {
        return style;
    }
}
