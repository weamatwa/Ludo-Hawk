# Question bank: member contributions (T2.7)

T2.7 asks every member to write or substantively revise at least 8 questions from the course lectures. This file tracks that work. It is separate from `questions.csv` and from `src/Model/BuiltInQuestions.java`, and it doesn't change the CSV format.

The lecture and slide behind each question are in [question_sources.md](question_sources.md).

## Current state

The bank has 36 questions, 12 per level, all checked against the lectures. They were drafted for the team in commit `095e338` (PR #29). The commit author doesn't show who wrote a question, so **no member's contribution is confirmed yet.**

The allocation below is a proposal. It says which questions each member is responsible for writing, revising or approving. **It is not proof of authorship.** A question counts as a member's contribution only when that member actually wrote or substantively revised it, and the evidence column says how.

## Subtasks

| Subtask | Member | Question ids (proposed) | Lecture references | Actual author or contribution evidence | Contribution status | Validation status |
|---|---|---|---|---|---|---|
| T2.7.1 | Weam Atwa | 1-8 | L1 slides 17, 19, 29-30, 51, 57, 63 (Q1-Q4); L2 slides 15, 18-19, 34, 54 (Q5-Q8) | None recorded yet | Pending | Validated (see below) |
| T2.7.2 | Mohammed Majdoub | 9-16 | L2 slides 51-52, 111 (Q9-Q10); L3 slides 7, 34, 54, 65, 68 (Q11-Q15); L4 slide 8 (Q16) | None recorded yet | Pending | Validated (see below) |
| T2.7.3 | Fawzi Saied Ahmad | 17-24 | L4 slides 11, 57, 60, 64, 75 (Q17-Q21); L5 slides 10, 16, 65 (Q22-Q24) | None recorded yet | Pending | Validated (see below) |
| T2.7.4 | Samir Elias | 25-32 | L5 slides 18, 54 (Q25-Q26); L6 slides 13, 24, 28, 38, 49 (Q27-Q30); L7 slides 21, 41 (Q31-Q32) | None recorded yet | Pending | Validated (see below) |
| Additional | Team | 33-36 | L7 slides 13, 28, 40, 44 | None recorded yet | Not part of a subtask | Validated (see below) |

Levels in each subtask:

| Subtask | Easy | Medium | Hard |
|---|---|---|---|
| T2.7.1 (Q1-Q8) | 3 | 4 | 1 |
| T2.7.2 (Q9-Q16) | 3 | 1 | 4 |
| T2.7.3 (Q17-Q24) | 3 | 3 | 2 |
| T2.7.4 (Q25-Q32) | 3 | 2 | 3 |
| Additional (Q33-Q36) | 0 | 2 | 2 |
| **Total** | **12** | **12** | **12** |

"Validated" means the question passes the automated checks and its correct answer was checked against the cited slide:
- It loads through `QuestionBankFile` with no skipped rows.
- It has 4 different answers and exactly one correct one.
- It is a single line, with no duplicate question.

These checks are covered by `BuiltInQuestionsTest`. Validation says the question is correct. It says nothing about who wrote it.

## How a subtask is completed

1. The member writes new questions, or substantively revises the proposed ones, from the lectures in `Desktop\הנדסת תוכנה\Lectures`. They can also swap in other question ids if the team agrees.
2. The change is recorded with evidence:
   - a commit by the member's own account (the change to `BuiltInQuestions.java` and `question_sources.md`), or
   - a written confirmation from the member, with the date and what they changed or checked.
3. The evidence is written in the table above, and the status becomes **Confirmed**.
4. The Scrum row for the subtask becomes **Completed**. The tests must still pass: 36 or more questions, enough per level, and the lecture and slide updated in `question_sources.md`.

A member who only reads the proposed questions and agrees with them hasn't written or revised them. The team decides whether that counts toward the 8, and records the decision here.

## Decisions log

| Date | Decision | By |
|---|---|---|
| 02.12.2026 | Four subtasks T2.7.1-T2.7.4 (8 questions each) and the proposed allocation Q1-Q8, Q9-Q16, Q17-Q24, Q25-Q32, with Q33-Q36 as additional team questions. All pending until real contributions are confirmed | Team request, recorded on PR #29 |
