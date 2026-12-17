-- HAWK Ludo: the 40 approved questions (13 easy, 14 medium, 13 hard), ids 1 to 40.
-- Generated on 17.12.2026 from supabase/seed/questions_seed_40.csv, which is the questions.csv the game itself
-- creates from Model/BuiltInQuestions.java (SeedFilesTest checks that the three agree). Questions 37 - 40 were
-- written in iteration 3 by Weam Atwa (37), Mohammed Majdoub (38), Fawzi Saied Ahmad (39) and Samir Elias (40).
--
-- Run it after the migration. It is safe to run again: the seed is applied only once (private.seed_log), so a
-- question the admin edited or deleted later is never brought back or overwritten; and an id already in the table is
-- skipped. Afterwards new questions get ids from 41 on.

begin;

create table if not exists private.seed_log (
    name       text primary key,
    applied_at timestamptz not null default now()
);
alter table private.seed_log enable row level security;
revoke all on table private.seed_log from public, anon, authenticated;

do $seed$
begin
    if exists (select 1 from private.seed_log where name = 'questions_v1_40') then
        raise notice 'questions_v1_40 was applied before; nothing changed';
        return;
    end if;
    insert into public.questions (id, level, question, answer_1, answer_2, answer_3, answer_4, correct_answer)
    values
        (1, 'easy', 'What are the four basic software process activities?', 'Requirements, coding, testing and retirement', 'Specification, development, validation and evolution', 'Planning, design, debugging and release', 'Analysis, implementation, integration and deployment', 2),
        (2, 'medium', 'What is the main drawback of the waterfall model?', 'It needs no documentation', 'Customers see working software too early', 'It is hard to accommodate change once the process is underway', 'It can''t be used for large systems', 3),
        (3, 'medium', 'Which agile principle says the team''s skills should be recognized and members left to find their own ways of working?', 'People, not process', 'Embrace change', 'Maintain simplicity', 'Customer involvement', 1),
        (4, 'hard', 'How are a software error, a software fault and a software failure related?', 'A failure in the code causes an error, which later becomes a fault', 'A fault reported by users becomes an error and then a failure', 'They are three names for the same problem', 'A programmer''s error is the source of a fault, which may cause a failure if it actually happens', 4),
        (5, 'easy', 'A requirement about response time or reliability is what kind of requirement?', 'Functional requirement', 'Domain requirement', 'Non-functional requirement', 'User story', 3),
        (6, 'easy', 'When writing requirements, which word is used for a mandatory requirement?', 'shall', 'should', 'may', 'could', 1),
        (7, 'medium', 'Which of these is a verifiable non-functional requirement rather than a goal?', 'The system should be easy to use', 'Medical staff shall be able to use all system functions after four hours of training', 'Users should enjoy working with the system', 'The system should be organized so that user errors are minimized', 2),
        (8, 'medium', 'Fixing a requirements error after delivery may cost up to how many times the cost of fixing an implementation error?', '2 times', '10 times', '1000 times', '100 times', 4),
        (9, 'hard', 'Which requirements elicitation technique studies how people really work, but can''t identify new features to add?', 'Closed interviews', 'Ethnography', 'Use cases', 'Requirements reviews', 2),
        (10, 'hard', 'In risk planning, which kind of strategy reduces the probability that a risk will arise?', 'Minimization strategy', 'Contingency plan', 'Avoidance strategy', 'Risk monitoring', 3),
        (11, 'easy', 'Which question does verification ask?', 'Are we building the product right?', 'Are we building the right product?', 'Is the product ready to be sold?', 'Is the budget big enough?', 1),
        (12, 'easy', 'According to the review guidelines, what should a review session do with the defects it finds?', 'Solve each one during the meeting', 'Decide which developer caused it', 'Raise and record them, not solve them in the session', 'Ignore the minor ones', 3),
        (13, 'medium', 'Which of these phases does the course say does not exist as a separate phase?', 'Design phase', 'Implementation phase', 'Maintenance phase', 'Testing phase', 4),
        (14, 'hard', 'If removing a defect during requirements specification costs 1, about how much does removing it cost during operation by the customer?', '2.5', '16', '110', '40', 3),
        (15, 'hard', 'In an inspection, who presents the reviewed material?', 'Usually the author', 'A team member who is not the author', 'The customer', 'The project manager', 2),
        (16, 'easy', 'Which UML diagram shows how a system reacts to internal and external events?', 'Class diagram', 'Use case diagram', 'Activity diagram', 'State diagram', 4),
        (17, 'easy', 'In MVC, which component manages user interaction such as key presses and mouse clicks?', 'Controller', 'Model', 'View', 'Database', 1),
        (18, 'medium', 'What does a context model show?', 'The order of method calls in one use case', 'What lies outside the system boundaries', 'The internal states of one object', 'The class inheritance hierarchy', 2),
        (19, 'medium', 'Which is a disadvantage of the client-server architecture?', 'Servers can''t be distributed across a network', 'General functionality can''t be shared by all clients', 'Each service is a single point of failure', 'Data in a shared database can be reached from one location only', 3),
        (20, 'hard', 'What is the difference between architectural drift and architectural erosion?', 'Drift adds design decisions that aren''t in the prescriptive architecture without violating it; erosion violates it', 'Drift violates the prescriptive architecture; erosion only adds new decisions', 'Drift happens before the system is built; erosion happens during requirements', 'There is no difference; both describe recovering the architecture from code', 1),
        (21, 'hard', 'Which architectural choice supports a security non-functional requirement?', 'Redundant components that can be replaced without stopping the system', 'Fine-grained self-contained components that are easy to change', 'Localizing critical operations in a few large components', 'A layered structure with the critical assets in the inner layers', 4),
        (22, 'easy', 'What does good design aim for?', 'Low cohesion and high coupling', 'High cohesion and low coupling', 'High cohesion and high coupling', 'Low cohesion and low coupling', 2),
        (23, 'easy', 'Which of Norman''s design principles means sending information back to the user about what has been done?', 'Mapping', 'Affordance', 'Feedback', 'Constraints', 3),
        (24, 'medium', 'In the GoF classification, which category does the Observer pattern belong to?', 'Behavioral', 'Creational', 'Structural', 'Architectural', 1),
        (25, 'medium', 'Which usability goal means it is easy to remember how to use a product?', 'Learnability', 'Utility', 'Efficiency', 'Memorability', 4),
        (26, 'hard', 'What is a cost of using the Singleton pattern?', 'It allows any number of instances of the class', 'Its global access point creates hidden dependencies, which makes unit testing harder', 'Every client must depend on an interface instead of the class', 'It removes all coupling between parts of the system', 2),
        (27, 'easy', 'What is black-box testing based on?', 'The structure of the code', 'The cyclomatic complexity of the program', 'The requirements, with no knowledge of the code', 'The variables that are initialized', 3),
        (28, 'medium', 'In loop testing, which iteration counts does the course technique try?', 'Only once and the maximum', 'Bypass, once, twice, typical, maximum - 1, maximum and maximum + 1', 'Only typical values', 'Zero and an endless number', 2),
        (29, 'hard', 'A flow graph has 11 edges and 9 nodes. What is its cyclomatic complexity?', '2', '18', '20', '4', 4),
        (30, 'hard', 'A password must be 8 to 16 characters long. Which lengths are the boundary values for this rule?', '7, 8, 16 and 17', '8 and 16 only', '0, 8, 16 and 100', '1, 7, 17 and 20', 1),
        (31, 'easy', 'What is regression testing?', 'Testing the system with real users at their site', 'Testing that changes haven''t broken code that worked before', 'Testing the system under a load that keeps growing', 'Testing one class in isolation', 2),
        (32, 'easy', 'Which three parts does an automated unit test have?', 'A setup part, a call part and an assertion part', 'A plan, a review and a report', 'A driver, a stub and a database', 'An input, a user and a screen', 1),
        (33, 'medium', 'Which integration order needs stubs?', 'Bottom-up', 'Big bang', 'Top-down', 'Alpha testing', 3),
        (34, 'medium', 'Who should be responsible for release testing?', 'The programmer who wrote the code', 'The customer only', 'An AI review tool', 'A separate team that wasn''t involved in developing the system', 4),
        (35, 'hard', 'What did Fucci et al. (2017) find about test-driven development?', 'Writing the test first was the main reason for better code', 'TDD made debugging harder', 'Working in small, steady steps helped; writing the test first made no notable difference', 'TDD can only be used in agile projects', 3),
        (36, 'hard', 'Which statement about inspections and testing is correct?', 'Inspections can check conformance with the customer''s real requirements', 'Inspections can''t check non-functional characteristics such as performance', 'During inspection, one error can hide another error', 'Testing and inspections are opposing techniques, so only one should be used', 2),
        (37, 'easy', 'In which architectural pattern does data flow through a chain of processing steps, as in a compiler or a billing system?', 'Repository', 'Pipe and filter', 'Microkernel', 'Broker', 2),
        (38, 'medium', 'Which of these is a problem with incremental delivery, not an advantage?', 'Early increments act as a prototype that helps find requirements for later increments', 'The highest-priority services tend to get the most testing', 'Requirements aren''t detailed until an increment is built, so it''s hard to find the common facilities that all increments need', 'Customers get some working functionality earlier', 3),
        (39, 'medium', 'According to the empirical thresholds in the lecture (Jones, 1996), what does a cyclomatic complexity above 50 mean?', 'Simple and easy to understand', 'Still manageable', 'High complexity', 'Practically untestable', 4),
        (40, 'hard', 'In the lecture''s fee-calculation flow graph, full path coverage needs 24 paths, but full line coverage needs only 3. Why?', 'Line coverage only tests the paths that can actually be reached, and path coverage also counts the ones that can''t', 'Line coverage only needs every statement to run at least once, while path coverage needs every possible combination of decision outcomes from entry to exit', 'Line coverage ignores branch nodes, so it only tests the main path through the graph', 'Path coverage counts each loop iteration as a separate path, and line coverage counts every loop only once', 2)
    on conflict (id) do nothing;
    insert into private.seed_log (name) values ('questions_v1_40');
end;
$seed$;

-- new questions continue after the highest id
select setval(pg_get_serial_sequence('public.questions', 'id'), (select coalesce(max(id), 1) from public.questions));

commit;
