package Analysis.academy;

import Model.BuiltInQuestions;
import Model.Question;

import java.util.List;

/**
 * Hawk's Insight: for every built-in question, why the right answer is right and which lecture slides say so. An
 * insight belongs to the question's words, not to its number, so a question that was edited or added in the question
 * file never gets an explanation of something else. {@code docs/questions/insights.md} lists them all for checking.
 *
 * @param slides page numbers in the lecture's PDF, as in {@code docs/questions/question_sources.md}
 */
public record Insight(int id, int lecture, String slides, String why) {

    private static final String[] LECTURES = {"Introduction", "Pre-project Activities", "Reviews",
        "Modeling and Architectural Design", "Detailed Design and User Interface", "White-Box and Black-Box Testing",
        "Testing During the Software Life Cycle"};

    private static final List<Insight> ALL = List.of(
            new Insight(1, 1, "17, 19, 57",
                    "Every process has to specify the system, develop it, validate that it does what the customer "
                    + "wants, and evolve it as needs change. Waterfall runs these four in sequence; incremental "
                    + "development interleaves them."),
            new Insight(2, 1, "29–30",
                    "A waterfall phase should be complete before the next one starts, so a late change means "
                    + "going back to finished work. It fits only when requirements are well understood and fairly "
                    + "stable. Size isn't the problem: the lecture says it is mostly used for large systems."),
            new Insight(3, 1, "63",
                    "This principle says to use the team's skills and let members develop their own ways of "
                    + "working. Embrace change is about new requirements, maintain simplicity about removing "
                    + "complexity, and customer involvement about the customer's role."),
            new Insight(4, 1, "51",
                    "It is a chain: a programmer makes an error, the error puts a fault in the software, and the "
                    + "fault may cause a failure if it actually happens. So a program can hold a fault for years "
                    + "and never fail."),
            new Insight(5, 2, "15",
                    "Response time and reliability are properties of the system, not services it offers, so they "
                    + "are non-functional. They can matter more than functions: if they are not met, the system may "
                    + "be useless."),
            new Insight(6, 2, "34",
                    "Shall marks a mandatory requirement and should a desirable one. Used the same way "
                    + "everywhere, one word tells the reader whether the requirement can be dropped."),
            new Insight(7, 2, "18–19",
                    "This one can be tested: train the staff for four hours, then check whether they can use "
                    + "every function. The other three are goals. They tell developers what users want but give no "
                    + "measure to test."),
            new Insight(8, 2, "54",
                    "The lecture's figure is up to 100 times. By then the design, the code and the tests may all "
                    + "rest on the wrong requirement, which is why validating requirements early is so important."),
            new Insight(9, 2, "51–52",
                    "Ethnography means watching people at work, so it shows how the work is really done, even the "
                    + "parts nobody explains. It suits existing processes. A feature that doesn't exist yet can't "
                    + "be observed."),
            new Insight(10, 2, "111",
                    "Avoidance reduces the probability that the risk arises. Minimization reduces its impact, and "
                    + "a contingency plan says what to do if it happens anyway."),
            new Insight(11, 3, "7",
                    "Verification is done at the end of each phase and asks whether we are building the product "
                    + "right. Validation comes before delivery and asks whether it is the right product for the "
                    + "client."),
            new Insight(12, 3, "54, 68",
                    "A review session looks for defects: raise each one, record it and move on. The session is "
                    + "short, so solving them there would use up the time. Fixes belong to the follow-up."),
            new Insight(13, 3, "7",
                    "The lecture says there is no testing phase. Testing goes on throughout software production: "
                    + "verification at the end of each phase, validation before delivery."),
            new Insight(14, 3, "34",
                    "The relative cost grows at every stage: 1 in requirements, 2.5 in design, 6.5 in unit test, "
                    + "16 in integration test, 40 in system test and 110 once the customer uses the system."),
            new Insight(15, 3, "65",
                    "In an inspection a team member who is not the author presents, and a trained moderator "
                    + "leads. In a walkthrough the presenter is usually the author. That is the difference to "
                    + "remember."),
            new Insight(16, 4, "8",
                    "A state diagram shows how the system reacts to internal and external events. Activity "
                    + "diagrams show the steps of a process, use case diagrams the interactions with the "
                    + "environment, and class diagrams the classes and their associations."),
            new Insight(17, 4, "60",
                    "The Controller receives key presses and mouse clicks and passes them to the View and the "
                    + "Model. The Model manages the data and the View presents it. This game is built the same way."),
            new Insight(18, 4, "11",
                    "A context model shows the system in its surroundings: what lies outside its boundaries. The "
                    + "other options look inside the system, which is the job of sequence, state and class "
                    + "diagrams."),
            new Insight(19, 4, "64",
                    "Each service is delivered by its own server, so when that server fails the service is gone. "
                    + "The other options turn real advantages around: servers can be distributed, and clients can "
                    + "share functions and data."),
            new Insight(20, 4, "75",
                    "Both add design decisions that the prescriptive architecture (the plan) does not include. "
                    + "Drift adds them without violating the plan. Erosion violates it."),
            new Insight(21, 4, "57",
                    "Layers put the critical assets deep inside, so an attacker must pass the outer layers first. "
                    + "The other options serve other goals: redundancy for availability, small components for "
                    + "maintainability, a few large ones for performance."),
            new Insight(22, 5, "10",
                    "High cohesion means each part does one job. Low coupling means parts know as little as "
                    + "possible about each other. If the email service changes, registration shouldn't have to "
                    + "change too."),
            new Insight(23, 5, "65",
                    "Feedback tells users what has just been done, with sound, highlighting or animation. A "
                    + "button that clicks or lights up when you press it is giving feedback."),
            new Insight(24, 5, "16",
                    "Observer is behavioral: it is about how objects tell each other that something changed. "
                    + "Creational patterns such as Singleton and Builder make objects. Structural ones such as "
                    + "Adapter and Composite put them together."),
            new Insight(25, 5, "54",
                    "Memorability is about coming back: do you still remember how to use it? Learnability is "
                    + "about how easy it is to learn at the start, efficiency about working quickly, and utility "
                    + "about offering the right functions."),
            new Insight(26, 5, "18",
                    "Any part of the system can use the single instance without declaring it, and that is hidden, "
                    + "high coupling. It is also hard to replace with a test version, so unit testing gets harder."),
            new Insight(27, 6, "13, 28",
                    "The tester knows nothing about the implementation, so the tests come from the requirements. "
                    + "Tests based on the structure of the code are white-box tests."),
            new Insight(28, 6, "38",
                    "Loop mistakes tend to sit at the ends. So the technique bypasses the loop, runs it once, "
                    + "twice and a typical number of times, then tries the maximum and one step on each side of it."),
            new Insight(29, 6, "24",
                    "Edges − nodes + 2, so 11 − 9 + 2 = 4. The trap is 11 − 9 = 2, which forgets the + 2."),
            new Insight(30, 6, "49",
                    "Lengths 8 to 16 are valid. The boundaries are the values on both sides of each limit: 7 and "
                    + "8 at the lower end, 16 and 17 at the upper end. Testing only 8 and 16 would miss a rule that "
                    + "lets 7 or 17 through."),
            new Insight(31, 7, "41",
                    "Regression testing checks that changes haven't broken code that already worked. It is "
                    + "expensive by hand but simple with automated tests, because all of them can run again after "
                    + "every change."),
            new Insight(32, 7, "21",
                    "Setup prepares the inputs and the expected outputs. The call runs the method being tested. "
                    + "The assertion compares the result with what was expected: true is a pass, false is a "
                    + "failure."),
            new Insight(33, 7, "28",
                    "Top-down starts at the top, which calls components that don't exist yet, so stubs simulate "
                    + "them. Bottom-up needs drivers instead. Big bang needs neither, but a failure is hard to "
                    + "locate."),
            new Insight(34, 7, "44",
                    "Release testing checks that the system meets its requirements and is good enough for "
                    + "external use, so a separate team should do it. The developers' own system testing "
                    + "concentrates on finding bugs."),
            new Insight(35, 7, "40",
                    "The study found that working in small, steady steps is what helped, and that writing the "
                    + "test first made no notable difference. The lecture still lists benefits of TDD (test-driven "
                    + "development), such as simplified debugging."),
            new Insight(36, 7, "13",
                    "An inspection doesn't run the program, so it can't check performance or usability. It checks "
                    + "the specification, not the customer's real requirements. Errors that hide other errors are a "
                    + "problem of testing. The two complement each other."),
            new Insight(37, 4, "66",
                    "Each step processes the data and passes it on, as in compilers and billing. In a repository "
                    + "all components share one data store, a microkernel is a small core with plug-ins, and a "
                    + "broker routes requests."),
            new Insight(38, 1, "41",
                    "Most systems need basic facilities that several parts use. If requirements are detailed only "
                    + "one increment at a time, those shared needs are hard to see early. The other three options "
                    + "are listed as advantages."),
            new Insight(39, 6, "24",
                    "The lecture's scale: under 5 is simple, up to 10 is still manageable, 20 or more is high "
                    + "complexity, and over 50 is practically untestable. It adds that some studies found no strong "
                    + "link between complexity and quality."),
            new Insight(40, 6, "20–21, 23",
                    "Three paths are enough to run every statement once. Path coverage needs every combination of "
                    + "decision outcomes, and each extra decision multiplies the number of paths, here up to 24."));

    public static List<Insight> all() {
        return ALL;
    }

    /** The insight for this question, or null when it isn't one of the built-in questions as they were written. */
    public static Insight of(Question q) {
        for (Question built : BuiltInQuestions.all()) {
            if (built.text().equals(q.text()) && right(built).equals(right(q))) {
                return ALL.stream().filter(i -> i.id == built.id()).findFirst().orElse(null);
            }
        }
        return null;
    }

    private static String right(Question q) {
        int i = q.correctAnswer();
        return i >= 0 && i < q.answers().size() ? q.answers().get(i) : "";
    }

    /** For example "Lecture 3, Reviews  ·  slide 7". */
    public String source() {
        boolean many = slides.contains(",") || slides.contains("–");
        return "Lecture " + lecture + ", " + LECTURES[lecture - 1] + "  ·  " + (many ? "slides " : "slide ") + slides;
    }
}
