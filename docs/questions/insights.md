# Hawk's Insight: the 40 explanations

Shown after a person answers a question. Mohammed checks each one; to change one, edit `src/Analysis/academy/Insight.java` and this file together (a test compares them).

"Not on the slide" marks reasoning that was added to the slide's own content. Check those first.

## 1. What are the four basic software process activities?

- [ ] checked
- **Answer:** Specification, development, validation and evolution
- **Insight:** Every process has to specify the system, develop it, validate that it does what the customer wants, and evolve it as needs change. Waterfall runs these four in sequence; incremental development interleaves them.
- **Source:** Lecture 1, slide 17, 19, 57

## 2. What is the main drawback of the waterfall model?

- [ ] checked
- **Answer:** It is hard to accommodate change once the process is underway
- **Insight:** A waterfall phase should be complete before the next one starts, so a late change means going back to finished work. It fits only when requirements are well understood and fairly stable. Size isn't the problem: the lecture says it is mostly used for large systems.
- **Source:** Lecture 1, slide 29–30
- **Not on the slide:** "going back to finished work"

## 3. Which agile principle says the team's skills should be recognized and members left to find their own ways of working?

- [ ] checked
- **Answer:** People, not process
- **Insight:** This principle says to use the team's skills and let members develop their own ways of working. Embrace change is about new requirements, maintain simplicity about removing complexity, and customer involvement about the customer's role.
- **Source:** Lecture 1, slide 63

## 4. How are a software error, a software fault and a software failure related?

- [ ] checked
- **Answer:** A programmer's error is the source of a fault, which may cause a failure if it actually happens
- **Insight:** It is a chain: a programmer makes an error, the error puts a fault in the software, and the fault may cause a failure if it actually happens. So a program can hold a fault for years and never fail.
- **Source:** Lecture 1, slide 51
- **Not on the slide:** the last sentence

## 5. A requirement about response time or reliability is what kind of requirement?

- [ ] checked
- **Answer:** Non-functional requirement
- **Insight:** Response time and reliability are properties of the system, not services it offers, so they are non-functional. They can matter more than functions: if they are not met, the system may be useless.
- **Source:** Lecture 2, slide 15

## 6. When writing requirements, which word is used for a mandatory requirement?

- [ ] checked
- **Answer:** shall
- **Insight:** Shall marks a mandatory requirement and should a desirable one. Used the same way everywhere, one word tells the reader whether the requirement can be dropped.
- **Source:** Lecture 2, slide 34
- **Not on the slide:** the last sentence

## 7. Which of these is a verifiable non-functional requirement rather than a goal?

- [ ] checked
- **Answer:** Medical staff shall be able to use all system functions after four hours of training
- **Insight:** This one can be tested: train the staff for four hours, then check whether they can use every function. The other three are goals. They tell developers what users want but give no measure to test.
- **Source:** Lecture 2, slide 18–19

## 8. Fixing a requirements error after delivery may cost up to how many times the cost of fixing an implementation error?

- [ ] checked
- **Answer:** 100 times
- **Insight:** The lecture's figure is up to 100 times. By then the design, the code and the tests may all rest on the wrong requirement, which is why validating requirements early is so important.
- **Source:** Lecture 2, slide 54
- **Not on the slide:** why it costs so much (design, code and tests rest on it)

## 9. Which requirements elicitation technique studies how people really work, but can't identify new features to add?

- [ ] checked
- **Answer:** Ethnography
- **Insight:** Ethnography means watching people at work, so it shows how the work is really done, even the parts nobody explains. It suits existing processes. A feature that doesn't exist yet can't be observed.
- **Source:** Lecture 2, slide 51–52
- **Not on the slide:** the last sentence (the reason)

## 10. In risk planning, which kind of strategy reduces the probability that a risk will arise?

- [ ] checked
- **Answer:** Avoidance strategy
- **Insight:** Avoidance reduces the probability that the risk arises. Minimization reduces its impact, and a contingency plan says what to do if it happens anyway.
- **Source:** Lecture 2, slide 111

## 11. Which question does verification ask?

- [ ] checked
- **Answer:** Are we building the product right?
- **Insight:** Verification is done at the end of each phase and asks whether we are building the product right. Validation comes before delivery and asks whether it is the right product for the client.
- **Source:** Lecture 3, slide 7

## 12. According to the review guidelines, what should a review session do with the defects it finds?

- [ ] checked
- **Answer:** Raise and record them, not solve them in the session
- **Insight:** A review session looks for defects: raise each one, record it and move on. The session is short, so solving them there would use up the time. Fixes belong to the follow-up.
- **Source:** Lecture 3, slide 54, 68
- **Not on the slide:** the last two sentences (the reason)

## 13. Which of these phases does the course say does not exist as a separate phase?

- [ ] checked
- **Answer:** Testing phase
- **Insight:** The lecture says there is no testing phase. Testing goes on throughout software production: verification at the end of each phase, validation before delivery.
- **Source:** Lecture 3, slide 7

## 14. If removing a defect during requirements specification costs 1, about how much does removing it cost during operation by the customer?

- [ ] checked
- **Answer:** 110
- **Insight:** The relative cost grows at every stage: 1 in requirements, 2.5 in design, 6.5 in unit test, 16 in integration test, 40 in system test and 110 once the customer uses the system.
- **Source:** Lecture 3, slide 34

## 15. In an inspection, who presents the reviewed material?

- [ ] checked
- **Answer:** A team member who is not the author
- **Insight:** In an inspection a team member who is not the author presents, and a trained moderator leads. In a walkthrough the presenter is usually the author. That is the difference to remember.
- **Source:** Lecture 3, slide 65

## 16. Which UML diagram shows how a system reacts to internal and external events?

- [ ] checked
- **Answer:** State diagram
- **Insight:** A state diagram shows how the system reacts to internal and external events. Activity diagrams show the steps of a process, use case diagrams the interactions with the environment, and class diagrams the classes and their associations.
- **Source:** Lecture 4, slide 8

## 17. In MVC, which component manages user interaction such as key presses and mouse clicks?

- [ ] checked
- **Answer:** Controller
- **Insight:** The Controller receives key presses and mouse clicks and passes them to the View and the Model. The Model manages the data and the View presents it. This game is built the same way.
- **Source:** Lecture 4, slide 60
- **Not on the slide:** the last sentence

## 18. What does a context model show?

- [ ] checked
- **Answer:** What lies outside the system boundaries
- **Insight:** A context model shows the system in its surroundings: what lies outside its boundaries. The other options look inside the system, which is the job of sequence, state and class diagrams.
- **Source:** Lecture 4, slide 11
- **Not on the slide:** the last sentence

## 19. Which is a disadvantage of the client-server architecture?

- [ ] checked
- **Answer:** Each service is a single point of failure
- **Insight:** Each service is delivered by its own server, so when that server fails the service is gone. The other options turn real advantages around: servers can be distributed, and clients can share functions and data.
- **Source:** Lecture 4, slide 64

## 20. What is the difference between architectural drift and architectural erosion?

- [ ] checked
- **Answer:** Drift adds design decisions that aren't in the prescriptive architecture without violating it; erosion violates it
- **Insight:** Both add design decisions that the prescriptive architecture (the plan) does not include. Drift adds them without violating the plan. Erosion violates it.
- **Source:** Lecture 4, slide 75

## 21. Which architectural choice supports a security non-functional requirement?

- [ ] checked
- **Answer:** A layered structure with the critical assets in the inner layers
- **Insight:** Layers put the critical assets deep inside, so an attacker must pass the outer layers first. The other options serve other goals: redundancy for availability, small components for maintainability, a few large ones for performance.
- **Source:** Lecture 4, slide 57
- **Not on the slide:** "an attacker must pass the outer layers first"

## 22. What does good design aim for?

- [ ] checked
- **Answer:** High cohesion and low coupling
- **Insight:** High cohesion means each part does one job. Low coupling means parts know as little as possible about each other. If the email service changes, registration shouldn't have to change too.
- **Source:** Lecture 5, slide 10

## 23. Which of Norman's design principles means sending information back to the user about what has been done?

- [ ] checked
- **Answer:** Feedback
- **Insight:** Feedback tells users what has just been done, with sound, highlighting or animation. A button that clicks or lights up when you press it is giving feedback.
- **Source:** Lecture 5, slide 65

## 24. In the GoF classification, which category does the Observer pattern belong to?

- [ ] checked
- **Answer:** Behavioral
- **Insight:** Observer is behavioral: it is about how objects tell each other that something changed. Creational patterns such as Singleton and Builder make objects. Structural ones such as Adapter and Composite put them together.
- **Source:** Lecture 5, slide 16
- **Not on the slide:** what each category means (the slide only lists the patterns)

## 25. Which usability goal means it is easy to remember how to use a product?

- [ ] checked
- **Answer:** Memorability
- **Insight:** Memorability is about coming back: do you still remember how to use it? Learnability is about how easy it is to learn at the start, efficiency about working quickly, and utility about offering the right functions.
- **Source:** Lecture 5, slide 54
- **Not on the slide:** the definitions of the other three goals

## 26. What is a cost of using the Singleton pattern?

- [ ] checked
- **Answer:** Its global access point creates hidden dependencies, which makes unit testing harder
- **Insight:** Any part of the system can use the single instance without declaring it, and that is hidden, high coupling. It is also hard to replace with a test version, so unit testing gets harder.
- **Source:** Lecture 5, slide 18

## 27. What is black-box testing based on?

- [ ] checked
- **Answer:** The requirements, with no knowledge of the code
- **Insight:** The tester knows nothing about the implementation, so the tests come from the requirements. Tests based on the structure of the code are white-box tests.
- **Source:** Lecture 6, slide 13, 28

## 28. In loop testing, which iteration counts does the course technique try?

- [ ] checked
- **Answer:** Bypass, once, twice, typical, maximum - 1, maximum and maximum + 1
- **Insight:** Loop mistakes tend to sit at the ends. So the technique bypasses the loop, runs it once, twice and a typical number of times, then tries the maximum and one step on each side of it.
- **Source:** Lecture 6, slide 38
- **Not on the slide:** the first sentence (the reason)

## 29. A flow graph has 11 edges and 9 nodes. What is its cyclomatic complexity?

- [ ] checked
- **Answer:** 4
- **Insight:** Edges − nodes + 2, so 11 − 9 + 2 = 4. The trap is 11 − 9 = 2, which forgets the + 2.
- **Source:** Lecture 6, slide 24
- **Not on the slide:** the last sentence

## 30. A password must be 8 to 16 characters long. Which lengths are the boundary values for this rule?

- [ ] checked
- **Answer:** 7, 8, 16 and 17
- **Insight:** Lengths 8 to 16 are valid. The boundaries are the values on both sides of each limit: 7 and 8 at the lower end, 16 and 17 at the upper end. Testing only 8 and 16 would miss a rule that lets 7 or 17 through.
- **Source:** Lecture 6, slide 49
- **Not on the slide:** the last sentence

## 31. What is regression testing?

- [ ] checked
- **Answer:** Testing that changes haven't broken code that worked before
- **Insight:** Regression testing checks that changes haven't broken code that already worked. It is expensive by hand but simple with automated tests, because all of them can run again after every change.
- **Source:** Lecture 7, slide 41

## 32. Which three parts does an automated unit test have?

- [ ] checked
- **Answer:** A setup part, a call part and an assertion part
- **Insight:** Setup prepares the inputs and the expected outputs. The call runs the method being tested. The assertion compares the result with what was expected: true is a pass, false is a failure.
- **Source:** Lecture 7, slide 21

## 33. Which integration order needs stubs?

- [ ] checked
- **Answer:** Top-down
- **Insight:** Top-down starts at the top, which calls components that don't exist yet, so stubs simulate them. Bottom-up needs drivers instead. Big bang needs neither, but a failure is hard to locate.
- **Source:** Lecture 7, slide 28

## 34. Who should be responsible for release testing?

- [ ] checked
- **Answer:** A separate team that wasn't involved in developing the system
- **Insight:** Release testing checks that the system meets its requirements and is good enough for external use, so a separate team should do it. The developers' own system testing concentrates on finding bugs.
- **Source:** Lecture 7, slide 44

## 35. What did Fucci et al. (2017) find about test-driven development?

- [ ] checked
- **Answer:** Working in small, steady steps helped; writing the test first made no notable difference
- **Insight:** The study found that working in small, steady steps is what helped, and that writing the test first made no notable difference. The lecture still lists benefits of TDD (test-driven development), such as simplified debugging.
- **Source:** Lecture 7, slide 40

## 36. Which statement about inspections and testing is correct?

- [ ] checked
- **Answer:** Inspections can't check non-functional characteristics such as performance
- **Insight:** An inspection doesn't run the program, so it can't check performance or usability. It checks the specification, not the customer's real requirements. Errors that hide other errors are a problem of testing. The two complement each other.
- **Source:** Lecture 7, slide 13

## 37. In which architectural pattern does data flow through a chain of processing steps, as in a compiler or a billing system?

- [ ] checked
- **Answer:** Pipe and filter
- **Insight:** Each step processes the data and passes it on, as in compilers and billing. In a repository all components share one data store, a microkernel is a small core with plug-ins, and a broker routes requests.
- **Source:** Lecture 4, slide 66

## 38. Which of these is a problem with incremental delivery, not an advantage?

- [ ] checked
- **Answer:** Requirements aren't detailed until an increment is built, so it's hard to find the common facilities that all increments need
- **Insight:** Most systems need basic facilities that several parts use. If requirements are detailed only one increment at a time, those shared needs are hard to see early. The other three options are listed as advantages.
- **Source:** Lecture 1, slide 41

## 39. According to the empirical thresholds in the lecture (Jones, 1996), what does a cyclomatic complexity above 50 mean?

- [ ] checked
- **Answer:** Practically untestable
- **Insight:** The lecture's scale: under 5 is simple, up to 10 is still manageable, 20 or more is high complexity, and over 50 is practically untestable. It adds that some studies found no strong link between complexity and quality.
- **Source:** Lecture 6, slide 24

## 40. In the lecture's fee-calculation flow graph, full path coverage needs 24 paths, but full line coverage needs only 3. Why?

- [ ] checked
- **Answer:** Line coverage only needs every statement to run at least once, while path coverage needs every possible combination of decision outcomes from entry to exit
- **Insight:** Three paths are enough to run every statement once. Path coverage needs every combination of decision outcomes, and each extra decision multiplies the number of paths, here up to 24.
- **Source:** Lecture 6, slide 20–21, 23
- **Not on the slide:** "each extra decision multiplies" (from the team's own note)
