package Model;

import java.util.ArrayList;
import java.util.List;

/**
 * The question bank the game starts with (FR-27, T2.7, T3.9): 40 questions from the course lectures (Lectures 1 to 7
 * of "Software Engineering and Software Quality Assurance in Information Systems"): the 36 of T2.7, 12 of each level,
 * and four written by the members in Iteration 3 (ids 37 to 40). When
 * questions.csv is missing, it is created with these questions (team decision); after that the file is the bank and
 * the admin changes it from the management screen. The lecture and slide behind every question are listed in
 * docs/questions/question_sources.md.
 */
public final class BuiltInQuestions {

    private BuiltInQuestions() {
    }

    /** The built-in questions with ids 1 to 40: the T2.7 questions in lecture order, then the members' questions. */
    public static List<Question> all() {
        List<Question> qs = new ArrayList<>();

        // Lecture 1 - Introduction
        add(qs, Difficulty.EASY, "What are the four basic software process activities?",
                "Requirements, coding, testing and retirement",
                "Specification, development, validation and evolution",
                "Planning, design, debugging and release",
                "Analysis, implementation, integration and deployment", 2);
        add(qs, Difficulty.MEDIUM, "What is the main drawback of the waterfall model?",
                "It needs no documentation",
                "Customers see working software too early",
                "It is hard to accommodate change once the process is underway",
                "It can't be used for large systems", 3);
        add(qs, Difficulty.MEDIUM,
                "Which agile principle says the team's skills should be recognized and members left to find their own ways of working?",
                "People, not process",
                "Embrace change",
                "Maintain simplicity",
                "Customer involvement", 1);
        add(qs, Difficulty.HARD, "How are a software error, a software fault and a software failure related?",
                "A failure in the code causes an error, which later becomes a fault",
                "A fault reported by users becomes an error and then a failure",
                "They are three names for the same problem",
                "A programmer's error is the source of a fault, which may cause a failure if it actually happens", 4);

        // Lecture 2 - Pre-project activities: requirements, planning, risk management
        add(qs, Difficulty.EASY, "A requirement about response time or reliability is what kind of requirement?",
                "Functional requirement",
                "Domain requirement",
                "Non-functional requirement",
                "User story", 3);
        add(qs, Difficulty.EASY, "When writing requirements, which word is used for a mandatory requirement?",
                "shall",
                "should",
                "may",
                "could", 1);
        add(qs, Difficulty.MEDIUM, "Which of these is a verifiable non-functional requirement rather than a goal?",
                "The system should be easy to use",
                "Medical staff shall be able to use all system functions after four hours of training",
                "Users should enjoy working with the system",
                "The system should be organized so that user errors are minimized", 2);
        add(qs, Difficulty.MEDIUM,
                "Fixing a requirements error after delivery may cost up to how many times the cost of fixing an implementation error?",
                "2 times",
                "10 times",
                "1000 times",
                "100 times", 4);
        add(qs, Difficulty.HARD,
                "Which requirements elicitation technique studies how people really work, but can't identify new features to add?",
                "Closed interviews",
                "Ethnography",
                "Use cases",
                "Requirements reviews", 2);
        add(qs, Difficulty.HARD, "In risk planning, which kind of strategy reduces the probability that a risk will arise?",
                "Minimization strategy",
                "Contingency plan",
                "Avoidance strategy",
                "Risk monitoring", 3);

        // Lecture 3 - Quality activities in the life cycle and reviews
        add(qs, Difficulty.EASY, "Which question does verification ask?",
                "Are we building the product right?",
                "Are we building the right product?",
                "Is the product ready to be sold?",
                "Is the budget big enough?", 1);
        add(qs, Difficulty.EASY, "According to the review guidelines, what should a review session do with the defects it finds?",
                "Solve each one during the meeting",
                "Decide which developer caused it",
                "Raise and record them, not solve them in the session",
                "Ignore the minor ones", 3);
        add(qs, Difficulty.MEDIUM, "Which of these phases does the course say does not exist as a separate phase?",
                "Design phase",
                "Implementation phase",
                "Maintenance phase",
                "Testing phase", 4);
        add(qs, Difficulty.HARD,
                "If removing a defect during requirements specification costs 1, about how much does removing it cost during operation by the customer?",
                "2.5",
                "16",
                "110",
                "40", 3);
        add(qs, Difficulty.HARD, "In an inspection, who presents the reviewed material?",
                "Usually the author",
                "A team member who is not the author",
                "The customer",
                "The project manager", 2);

        // Lecture 4 - Modeling reminder and architectural design
        add(qs, Difficulty.EASY, "Which UML diagram shows how a system reacts to internal and external events?",
                "Class diagram",
                "Use case diagram",
                "Activity diagram",
                "State diagram", 4);
        add(qs, Difficulty.EASY, "In MVC, which component manages user interaction such as key presses and mouse clicks?",
                "Controller",
                "Model",
                "View",
                "Database", 1);
        add(qs, Difficulty.MEDIUM, "What does a context model show?",
                "The order of method calls in one use case",
                "What lies outside the system boundaries",
                "The internal states of one object",
                "The class inheritance hierarchy", 2);
        add(qs, Difficulty.MEDIUM, "Which is a disadvantage of the client-server architecture?",
                "Servers can't be distributed across a network",
                "General functionality can't be shared by all clients",
                "Each service is a single point of failure",
                "Data in a shared database can be reached from one location only", 3);
        add(qs, Difficulty.HARD, "What is the difference between architectural drift and architectural erosion?",
                "Drift adds design decisions that aren't in the prescriptive architecture without violating it; erosion violates it",
                "Drift violates the prescriptive architecture; erosion only adds new decisions",
                "Drift happens before the system is built; erosion happens during requirements",
                "There is no difference; both describe recovering the architecture from code", 1);
        add(qs, Difficulty.HARD, "Which architectural choice supports a security non-functional requirement?",
                "Redundant components that can be replaced without stopping the system",
                "Fine-grained self-contained components that are easy to change",
                "Localizing critical operations in a few large components",
                "A layered structure with the critical assets in the inner layers", 4);

        // Lecture 5 - Detailed design, design patterns and user interfaces
        add(qs, Difficulty.EASY, "What does good design aim for?",
                "Low cohesion and high coupling",
                "High cohesion and low coupling",
                "High cohesion and high coupling",
                "Low cohesion and low coupling", 2);
        add(qs, Difficulty.EASY,
                "Which of Norman's design principles means sending information back to the user about what has been done?",
                "Mapping",
                "Affordance",
                "Feedback",
                "Constraints", 3);
        add(qs, Difficulty.MEDIUM, "In the GoF classification, which category does the Observer pattern belong to?",
                "Behavioral",
                "Creational",
                "Structural",
                "Architectural", 1);
        add(qs, Difficulty.MEDIUM, "Which usability goal means it is easy to remember how to use a product?",
                "Learnability",
                "Utility",
                "Efficiency",
                "Memorability", 4);
        add(qs, Difficulty.HARD, "What is a cost of using the Singleton pattern?",
                "It allows any number of instances of the class",
                "Its global access point creates hidden dependencies, which makes unit testing harder",
                "Every client must depend on an interface instead of the class",
                "It removes all coupling between parts of the system", 2);

        // Lecture 6 - Software testing: white-box and black-box testing
        add(qs, Difficulty.EASY, "What is black-box testing based on?",
                "The structure of the code",
                "The cyclomatic complexity of the program",
                "The requirements, with no knowledge of the code",
                "The variables that are initialized", 3);
        add(qs, Difficulty.MEDIUM, "In loop testing, which iteration counts does the course technique try?",
                "Only once and the maximum",
                "Bypass, once, twice, typical, maximum - 1, maximum and maximum + 1",
                "Only typical values",
                "Zero and an endless number", 2);
        add(qs, Difficulty.HARD, "A flow graph has 11 edges and 9 nodes. What is its cyclomatic complexity?",
                "2",
                "18",
                "20",
                "4", 4);
        add(qs, Difficulty.HARD,
                "A password must be 8 to 16 characters long. Which lengths are the boundary values for this rule?",
                "7, 8, 16 and 17",
                "8 and 16 only",
                "0, 8, 16 and 100",
                "1, 7, 17 and 20", 1);

        // Lecture 7 - Software testing during the life cycle
        add(qs, Difficulty.EASY, "What is regression testing?",
                "Testing the system with real users at their site",
                "Testing that changes haven't broken code that worked before",
                "Testing the system under a load that keeps growing",
                "Testing one class in isolation", 2);
        add(qs, Difficulty.EASY, "Which three parts does an automated unit test have?",
                "A setup part, a call part and an assertion part",
                "A plan, a review and a report",
                "A driver, a stub and a database",
                "An input, a user and a screen", 1);
        add(qs, Difficulty.MEDIUM, "Which integration order needs stubs?",
                "Bottom-up",
                "Big bang",
                "Top-down",
                "Alpha testing", 3);
        add(qs, Difficulty.MEDIUM, "Who should be responsible for release testing?",
                "The programmer who wrote the code",
                "The customer only",
                "An AI review tool",
                "A separate team that wasn't involved in developing the system", 4);
        add(qs, Difficulty.HARD, "What did Fucci et al. (2017) find about test-driven development?",
                "Writing the test first was the main reason for better code",
                "TDD made debugging harder",
                "Working in small, steady steps helped; writing the test first made no notable difference",
                "TDD can only be used in agile projects", 3);
        add(qs, Difficulty.HARD, "Which statement about inspections and testing is correct?",
                "Inspections can check conformance with the customer's real requirements",
                "Inspections can't check non-functional characteristics such as performance",
                "During inspection, one error can hide another error",
                "Testing and inspections are opposing techniques, so only one should be used", 2);

        // T3.9 - written by the members (author, lecture and slide in docs/questions/question_sources.md)
        add(qs, Difficulty.EASY,
                "In which architectural pattern does data flow through a chain of processing steps, as in a compiler or a billing system?",
                "Repository",
                "Pipe and filter",
                "Microkernel",
                "Broker", 2);
        add(qs, Difficulty.MEDIUM, "Which of these is a problem with incremental delivery, not an advantage?",
                "Early increments act as a prototype that helps find requirements for later increments",
                "The highest-priority services tend to get the most testing",
                "Requirements aren't detailed until an increment is built, so it's hard to find the common facilities that all increments need",
                "Customers get some working functionality earlier", 3);
        add(qs, Difficulty.MEDIUM,
                "According to the empirical thresholds in the lecture (Jones, 1996), what does a cyclomatic complexity above 50 mean?",
                "Simple and easy to understand",
                "Still manageable",
                "High complexity",
                "Practically untestable", 4);
        add(qs, Difficulty.HARD,
                "In the lecture's fee-calculation flow graph, full path coverage needs 24 paths, but full line coverage needs only 3. Why?",
                "Line coverage only tests the paths that can actually be reached, and path coverage also counts the ones that can't",
                "Line coverage only needs every statement to run at least once, while path coverage needs every possible combination of decision outcomes from entry to exit",
                "Line coverage ignores branch nodes, so it only tests the main path through the graph",
                "Path coverage counts each loop iteration as a separate path, and line coverage counts every loop only once", 2);
        return List.copyOf(qs);
    }

    /** Adds a question with the next id; {@code correct} is the number (1 to 4) of the correct answer. */
    private static void add(List<Question> qs, Difficulty level, String text, String a1, String a2, String a3, String a4,
            int correct) {
        qs.add(new Question(qs.size() + 1, text, level, List.of(a1, a2, a3, a4), correct - 1));
    }
}
