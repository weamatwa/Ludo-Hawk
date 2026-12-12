# Question bank: question sets and contributions (T2.7, T3.9)

This file records how the T2.7 question bank was prepared and how its question sets are split between the members. It is separate from `questions.csv` and from `src/Model/BuiltInQuestions.java`, and it doesn't change the CSV format.

The lecture and slide behind each question are in [question_sources.md](question_sources.md).

## How the bank was prepared

- **Drafting:** all 36 questions were drafted with Claude, an AI assistant, from the seven course lectures in `Desktop\הנדסת תוכנה\Lectures`. The team authorized this. Every correct answer was checked against its lecture slide.
- **Integration:** Fawzi integrated the bank into the game. He committed and pushed it on `iteration2/fawzi` (PR #29). The commit author shows who was responsible for the integration, not who wrote the questions.
- **No member-written questions:** no member's own question text is in the bank. Separate GitHub commits from the members are not required.

## Question sets (task allocation, not authorship)

The 36 questions are split into four sets of eight, one per member, plus four additional questions. A set is a **task allocation**: the member it is assigned to is responsible for reviewing and approving it. **It does not mean the member wrote those questions.** Reviewing or approving a set is recorded as review, not as writing.

| Subtask | Assigned to | Questions | Lectures and slides | Drafted by | Set prepared and integrated | Member review / approval | Personal authorship |
|---|---|---|---|---|---|---|---|
| T2.7.1 | Weam Atwa | Q1-Q8 | L1 slides 17, 19, 29-30, 51, 57, 63 (Q1-Q4); L2 slides 15, 18-19, 34, 54 (Q5-Q8) | Claude (AI-assisted) | Yes, PR #29 | Not recorded yet | Not claimed |
| T2.7.2 | Mohammed Majdoub | Q9-Q16 | L2 slides 51-52, 111 (Q9-Q10); L3 slides 7, 34, 54, 65, 68 (Q11-Q15); L4 slide 8 (Q16) | Claude (AI-assisted) | Yes, PR #29 | Not recorded yet | Not claimed |
| T2.7.3 | Fawzi Saied Ahmad | Q17-Q24 | L4 slides 11, 57, 60, 64, 75 (Q17-Q21); L5 slides 10, 16, 65 (Q22-Q24) | Claude (AI-assisted) | Yes, PR #29 | Not recorded yet | Not claimed |
| T2.7.4 | Samir Elias | Q25-Q32 | L5 slides 18, 54 (Q25-Q26); L6 slides 13, 24, 28, 38, 49 (Q27-Q30); L7 slides 21, 41 (Q31-Q32) | Claude (AI-assisted) | Yes, PR #29 | Not recorded yet | Not claimed |
| Additional | Team | Q33-Q36 | L7 slides 13, 28, 40, 44 | Claude (AI-assisted) | Yes, PR #29 | Not part of a set | Not claimed |

Levels in each set:

| Set | Easy | Medium | Hard |
|---|---|---|---|
| T2.7.1 (Q1-Q8) | 3 | 4 | 1 |
| T2.7.2 (Q9-Q16) | 3 | 1 | 4 |
| T2.7.3 (Q17-Q24) | 3 | 3 | 2 |
| T2.7.4 (Q25-Q32) | 3 | 2 | 3 |
| Additional (Q33-Q36) | 0 | 2 | 2 |
| **Total** | **12** | **12** | **12** |

The course leaves each question's level to whoever sets it (TA answer 72). A member reviewing their set may propose a different level, as long as every level keeps enough questions for random choice (TA answer 58).

## Validation

`BuiltInQuestionsTest` checks that every question loads through `QuestionBankFile` with no skipped rows, fits on one line, has unique question text, and has four distinct answers with one valid answer index. Comparing the marked answers with the cited slides requires a slide review.

## Question review

| Member | Questions | Reviewed by | Date |
|---|---|---|---|
| Weam Atwa | Q1-Q8 | | |
| Mohammed Majdoub | Q9-Q16 | | |
| Fawzi Saied Ahmad | Q17-Q24 | | |
| Samir Elias | Q25-Q32 | | |

After checking a set against the cited slides, record the reviewer and date. Record any requested changes with the review. If a member rewrites a question, record authorship for that question only.

## Earlier plan and what replaced it

The first plan for T2.7 said every member would write at least 8 questions. The team first reported that members had sent their questions to Fawzi for integration. No member's questions were supplied, and the bank contained no member-written text. The team then authorized AI-assisted drafting of the whole bank from the lectures, with each member's set as a task allocation. The per-member writing requirement in the team's plan is therefore **not met** and isn't claimed. It comes from the team's own Scrum plan, not from the course requirements: FR-27, the project description and the TA answers ask for the bank, not for a split by author.

## Decisions log

| Date | Decision | By |
|---|---|---|
| 02.12.2026 | Four subtasks T2.7.1-T2.7.4, 8 questions each: Q1-Q8, Q9-Q16, Q17-Q24, Q25-Q32. Q33-Q36 additional | Team |
| 02.12.2026 | Centralized integration through Fawzi; no per-member GitHub commits required | Team |
| 02.12.2026 | The team reported all four subtasks complete (members sent questions to Fawzi). Not verified: no member questions were supplied | Team-reported |
| 02.12.2026 | AI-assisted drafting of the whole bank from the lectures is authorized. The four subtasks are task allocations for review, not personal authorship | Team instruction |

## Iteration 3: questions written by the members (T3.9)

In Iteration 3 each member wrote one question, and the team approved all four. They are in the game exactly as approved, as ids 37 to 40 after the 36 T2.7 questions, and the bank now has 40 questions: 13 easy, 14 medium and 13 hard. Unlike the T2.7 sets, these are personal authorship. Fawzi integrated them on `iteration2/fawzi` (T3.9). As in T2.7, the commit author shows who integrated them, not who wrote them.

| Id | Level | Author | Lecture, slide |
|---|---|---|---|
| 37 | Easy | Weam Atwa | L4, slide 66 |
| 38 | Medium | Mohammed Majdoub | L1, slide 41 |
| 39 | Medium | Fawzi Saied Ahmad | L6, slide 24 |
| 40 | Hard | Samir Elias | L6, slides 20-21, 23 |

The full questions, their correct answers, the authors' explanations and the slide check are in [question_sources.md](question_sources.md).

**An existing questions.csv isn't changed:** the game only creates questions.csv from the built-in questions when the file is missing, and never overwrites a file that is there. A questions.csv made by an earlier version keeps its 36 questions. To get all 40, delete that file before starting the game (it is created again), or add the four questions from the management screen.
