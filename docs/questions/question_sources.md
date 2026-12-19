# Question bank: where every question comes from (T2.7, T3.9)

The game's built-in question bank is in `src/Model/BuiltInQuestions.java`. Since Iteration 3 the game reads its questions from the team's Supabase database (table `questions`, 40 questions, seeded from `supabase/seed/questions_seed_40.csv`); the local `questions.csv` of Iteration 2 is no longer used by the released game. Neither the database nor the seed has a column for sources, so this file records them.

## Sources

All questions come from the seven course lectures of *Software Engineering and Software Quality Assurance in Information Systems* (214-3610-1):

| Lecture | File |
|---|---|
| 1 | `Lecture01-Introduction.pdf` |
| 2 | `Lecture02-Software Components in the Project Life Cycle.pdf` (title slide: "Pre-project Activities") |
| 3 | `Lecture03-Reviews.pdf` |
| 4 | `Lecture04-ModelingRedminder_ArchiterctualDesign.pdf` |
| 5 | `Lecture05-DetailedDesign-UserInterface.pdf` |
| 6 | `Lecture06-SoftwareTesting-WhiteBlackBoxTesting.pdf` |
| 7 | `Lecture07-SoftwareTesting-TestingDuringTheSoftwareLifeCycle.pdf` |

"Slide" below is the page number in the PDF. Every correct answer was checked against the text on that slide.

## Totals

| | Easy | Medium | Hard | Total |
|---|---|---|---|---|
| Lecture 1 | 1 | 2 | 1 | 4 |
| Lecture 2 | 2 | 2 | 2 | 6 |
| Lecture 3 | 2 | 1 | 2 | 5 |
| Lecture 4 | 2 | 2 | 2 | 6 |
| Lecture 5 | 2 | 2 | 1 | 5 |
| Lecture 6 | 1 | 1 | 2 | 4 |
| Lecture 7 | 2 | 2 | 2 | 6 |
| **Total, T2.7 (ids 1-36)** | **12** | **12** | **12** | **36** |
| T3.9, members' questions (ids 37-40) | 1 | 2 | 1 | 4 |
| **Total** | **13** | **14** | **13** | **40** |

The four T3.9 questions come from Lecture 4 (id 37), Lecture 1 (id 38) and Lecture 6 (ids 39 and 40), so the per-lecture rows above count the T2.7 questions only.

The levels: the course leaves a question's level to whoever writes it, based on how complex it is within the course material (TA answer 72). The levels below are the ones set when the bank was integrated. The author of a question may change its level, as long as every level keeps enough questions for random choice (TA answer 58).

## Authors

The 36 T2.7 questions (ids 1-36) were drafted with Claude, an AI assistant, from the lectures, as the team authorized. Fawzi integrated them into the game. They are split into four sets of eight, one per member (T2.7.1-T2.7.4), plus four additional questions. A set is a task allocation for review, not personal authorship. The sets and the members' reviews are tracked in [member_contributions.md](member_contributions.md).

## Questions

| Id | Level | Question (short) | Correct answer | Lecture, slide | Topic |
|---|---|---|---|---|---|
| 1 | Easy | The four basic software process activities | Specification, development, validation and evolution | L1, slides 17, 19, 57 | Software process |
| 2 | Medium | Main drawback of the waterfall model | Hard to accommodate change once the process is underway | L1, slides 29–30 | Process models |
| 3 | Medium | Agile principle about the team's skills and own ways of working | People, not process | L1, slide 63 | Agile principles |
| 4 | Hard | How error, fault and failure are related | A programmer's error is the source of a fault, which may cause a failure if it actually happens | L1, slide 51 | SQA basics |
| 5 | Easy | Kind of requirement for response time or reliability | Non-functional requirement | L2, slide 15 | Requirement types |
| 6 | Easy | Word used for a mandatory requirement | shall | L2, slide 34 | Writing requirements |
| 7 | Medium | Verifiable non-functional requirement vs. goal | "Medical staff shall be able to use all system functions after four hours of training" | L2, slides 18–19 | Goals and requirements |
| 8 | Medium | Cost of fixing a requirements error after delivery | 100 times | L2, slide 54 | Requirements validation |
| 9 | Hard | Elicitation technique that studies real work but can't find new features | Ethnography | L2, slides 51–52 | Requirements elicitation |
| 10 | Hard | Risk strategy that reduces the probability of a risk | Avoidance strategy | L2, slide 111 | Risk planning |
| 11 | Easy | Question verification asks | Are we building the product right? | L3, slide 7 (also L7, slide 10) | Verification and validation |
| 12 | Easy | What a review session does with defects | Raise and record them, not solve them in the session | L3, slides 54, 68 | Conducting reviews |
| 13 | Medium | Phase that doesn't exist separately | Testing phase | L3, slide 7 | Project life cycle |
| 14 | Hard | Relative cost of removing a defect during operation by the customer | 110 | L3, slide 34 | Defect removal cost |
| 15 | Hard | Who presents the material in an inspection | A team member who is not the author | L3, slide 65 | Inspection vs. walkthrough |
| 16 | Easy | UML diagram for reactions to internal and external events | State diagram | L4, slide 8 | UML diagram types |
| 17 | Easy | MVC component that manages user interaction | Controller | L4, slide 60 | MVC pattern |
| 18 | Medium | What a context model shows | What lies outside the system boundaries | L4, slide 11 | Context models |
| 19 | Medium | Disadvantage of client-server | Each service is a single point of failure | L4, slide 64 | Client-server architecture |
| 20 | Hard | Architectural drift vs. erosion | Drift adds decisions not in the prescriptive architecture without violating it; erosion violates it | L4, slide 75 | Architectural degradation |
| 21 | Hard | Architectural choice for security | A layered structure with the critical assets in the inner layers | L4, slide 57 | Architecture and NFRs |
| 22 | Easy | What good design aims for | High cohesion and low coupling | L5, slide 10 | Coupling and cohesion |
| 23 | Easy | Norman principle of sending information back to the user | Feedback | L5, slide 65 | Norman's principles |
| 24 | Medium | GoF category of Observer | Behavioral | L5, slide 16 | Design patterns |
| 25 | Medium | Usability goal of being easy to remember | Memorability | L5, slide 54 | Usability goals |
| 26 | Hard | A cost of Singleton | Its global access point creates hidden dependencies, which makes unit testing harder | L5, slide 18 | Singleton consequences |
| 27 | Easy | What black-box testing is based on | The requirements, with no knowledge of the code | L6, slides 13, 28 | Test strategies |
| 28 | Medium | Iteration counts tried in loop testing | Bypass, once, twice, typical, maximum - 1, maximum and maximum + 1 | L6, slide 38 | Loop testing |
| 29 | Hard | Cyclomatic complexity of a graph with 11 edges and 9 nodes | 4 (edges − nodes + 2) | L6, slide 24 | Cyclomatic complexity |
| 30 | Hard | Boundary values for an 8 to 16 character rule | 7, 8, 16 and 17 | L6, slide 49 | Equivalence classes, boundaries |
| 31 | Easy | What regression testing is | Testing that changes haven't broken code that worked before | L7, slide 41 | Regression testing |
| 32 | Easy | The three parts of an automated unit test | Setup, call and assertion | L7, slide 21 | Automated testing |
| 33 | Medium | Integration order that needs stubs | Top-down | L7, slide 28 | Integration testing |
| 34 | Medium | Who should do release testing | A separate team that wasn't involved in developing the system | L7, slide 44 | Release testing |
| 35 | Hard | What Fucci et al. (2017) found about TDD | Working in small, steady steps helped; writing the test first made no notable difference | L7, slide 40 | Test-driven development |
| 36 | Hard | Correct statement about inspections and testing | Inspections can't check non-functional characteristics such as performance | L7, slide 13 | Inspections and testing |

## Questions written by the members (T3.9)

Each member wrote one question in Iteration 3, and the team approved all four. Their wording, answers, correct answers and levels are used exactly as approved. The question file has no author column, so the authors are recorded here and in [member_contributions.md](member_contributions.md).

| Id | Level | Author | Question (short) | Correct answer | Lecture, slide | Topic |
|---|---|---|---|---|---|---|
| 37 | Easy | Weam Atwa | Pattern where data flows through a chain of processing steps | 2: Pipe and filter | L4, slide 66 | Architecture patterns |
| 38 | Medium | Mohammed Majdoub | A problem with incremental delivery, not an advantage | 3: Requirements aren't detailed until an increment is built, so it's hard to find the common facilities that all increments need | L1, slide 41 | Incremental delivery |
| 39 | Medium | Fawzi Saied Ahmad | What a cyclomatic complexity above 50 means (Jones, 1996) | 4: Practically untestable | L6, slide 24 | Cyclomatic complexity |
| 40 | Hard | Samir Elias | Why full path coverage needs 24 paths but line coverage only 3 | 2: Line coverage only needs every statement to run at least once, while path coverage needs every possible combination of decision outcomes from entry to exit | L6, slides 20-21, 23 | Coverage levels |

The authors' explanations:

- **37:** Repository means one shared data store (for example an IDE). Microkernel means a small core plus plug-ins (for example Eclipse). Broker means a mediator that routes requests.
- **38:** The slide lists options 1, 2 and 4 as advantages.
- **39:** The scale shown in the lecture is: under 5 is simple, 10 is still manageable, 20 is high complexity, over 50 is practically untestable.
- **40:** A few paths can run every node, but each extra decision multiplies the number of full paths. The team's note also references slide 23 and cyclomatic complexity.

**Checked against the slides (12.12.2026):** every cited slide was read in the lecture PDFs, and each correct answer matches its slide. L4, slide 66 lists repository, pipe and filter, broker and microkernel with these examples. L1, slide 41 lists the common-facilities problem under "Problems" and options 1, 2 and 4 under "Advantages". L6, slide 24 gives the Jones (1996) scale. L6, slides 20-21 show the fee-calculation graph with 24 paths for path coverage and 3 for line coverage, and slide 23 defines cyclomatic complexity. Note: as everywhere in this file, "slide" means the page number in the PDF. The printed number at the bottom of L4, PDF page 66 is 71.

## Notes

- **Pages without readable text:** most slides with almost no text are section dividers. A few show their content only as a picture: L2, slides 88–89 (bar charts); L4, slides 29 and 31 (class diagrams); L5, slides 62–64 and 69 (examples); L7, slide 38 (TDD diagram). One slide has no text at all (L5, slide 46). No question depends on any of them.
- **Wrong answers:** they are plausible but contradicted by the lecture. For example, in question 36 "one error can hide another" is true of testing, not inspection (L7, slide 13). In question 21 the other three options are the lecture's choices for availability, maintainability and performance (L4, slide 57).
- **Excel:** every question and answer is a single line, so the file stays safe to edit in Excel and save as "CSV UTF-8".
