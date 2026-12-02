# Question bank: member contributions (T2.7)

T2.7 asks every member to write or substantively revise at least 8 questions from the course lectures. This file tracks that work. It is separate from `questions.csv` and from `src/Model/BuiltInQuestions.java`, and it doesn't change the CSV format.

The lecture and slide behind each question are in [question_sources.md](question_sources.md).

## Team workflow (centralized integration, team-reported)

The team reports that T2.7 used a centralized integration workflow:

1. Each member wrote eight lecture-based questions.
2. Members sent their questions to Fawzi.
3. Fawzi integrated them into the question database (`BuiltInQuestions.java`).
4. Fawzi committed and pushed the integrated work on `iteration2/fawzi` (PR #29).
5. The commit author shows who was responsible for the integration, not who wrote each question.

Separate GitHub commits from the other members are therefore **not required**. A member's contribution is recorded from their submission to the integrator.

This is the team's own description of the workflow. No submissions, dates or messages have been supplied as evidence, so none is listed here.

## Current state

The bank has 36 questions, 12 per level, all checked against the lectures. **The questions now in the bank (commit `095e338`) were drafted from the lectures during the integration itself. No question text submitted by a member was used in that commit.** So the questions in the bank can't yet be credited to the members, and the mapping below is only the planned allocation.

To complete a subtask, one of the following is needed:
- **Integrate the member's submission:** the member's eight submitted questions replace or revise the questions in their range. Their lecture and slide are recorded in `question_sources.md`.
- **Confirm the questions as their own:** the member confirms that the questions in their range match what they submitted, with the submission date and how it was sent. This applies only if that is actually the case.

## Subtasks

"Team-reported" is what the team says was done. "Verified authorship" is set only when a member's eight questions are confirmed against the integrated bank. On 02.12.2026 the team reported all four subtasks complete. The bank hasn't changed since commit `095e338` and contains no member-submitted text, so none is verified yet.


| Subtask | Member | Question ids (planned) | Lecture references | Contribution evidence | Team-reported | Verified authorship | Validation status |
|---|---|---|---|---|---|---|---|
| T2.7.1 | Weam Atwa | 1-8 | L1 slides 17, 19, 29-30, 51, 57, 63 (Q1-Q4); L2 slides 15, 18-19, 34, 54 (Q5-Q8) | Team-reported: wrote 8 questions and sent them to the integrator. Submission not recorded; not yet in the bank | Complete (02.12.2026) | Not verified | Validated (see below) |
| T2.7.2 | Mohammed Majdoub | 9-16 | L2 slides 51-52, 111 (Q9-Q10); L3 slides 7, 34, 54, 65, 68 (Q11-Q15); L4 slide 8 (Q16) | Team-reported: wrote 8 questions and sent them to the integrator. Submission not recorded; not yet in the bank | Complete (02.12.2026) | Not verified | Validated (see below) |
| T2.7.3 | Fawzi Saied Ahmad | 17-24 | L4 slides 11, 57, 60, 64, 75 (Q17-Q21); L5 slides 10, 16, 65 (Q22-Q24) | Team-reported: wrote 8 questions; integrator of the bank. His own 8 not recorded; not yet in the bank | Complete (02.12.2026) | Not verified | Validated (see below) |
| T2.7.4 | Samir Elias | 25-32 | L5 slides 18, 54 (Q25-Q26); L6 slides 13, 24, 28, 38, 49 (Q27-Q30); L7 slides 21, 41 (Q31-Q32) | Team-reported: wrote 8 questions and sent them to the integrator. Submission not recorded; not yet in the bank | Complete (02.12.2026) | Not verified | Validated (see below) |
| Additional | Unspecified | 33-36 | L7 slides 13, 28, 40, 44 | Authorship not specified | Not part of a subtask | Not specified | Validated (see below) |

Levels in each range:

| Subtask | Easy | Medium | Hard |
|---|---|---|---|
| T2.7.1 (Q1-Q8) | 3 | 4 | 1 |
| T2.7.2 (Q9-Q16) | 3 | 1 | 4 |
| T2.7.3 (Q17-Q24) | 3 | 3 | 2 |
| T2.7.4 (Q25-Q32) | 3 | 2 | 3 |
| Additional (Q33-Q36) | 0 | 2 | 2 |
| **Total** | **12** | **12** | **12** |

The level of each question is set by whoever writes it (TA answer 72), so members may change the levels in their range when their questions are integrated. Each level must keep enough questions for random choice (TA answer 58).

"Validated" means the question passes the automated checks and its correct answer was checked against the cited slide:
- It loads through `QuestionBankFile` with no skipped rows.
- It has 4 different answers and exactly one correct one.
- It is a single line, with no duplicate question.

These checks are covered by `BuiltInQuestionsTest`. Validation says the question is correct. It says nothing about who wrote it.

## How a subtask is completed

1. The member's eight questions are in the bank: either integrated from their submission, or confirmed by them as matching it.
2. The table above records the evidence: the submission date, and how it was sent or confirmed. No GitHub commit from the member is needed.
3. "Verified authorship" becomes **Verified**, and the Scrum row for the subtask becomes **Completed**.
4. The tests still pass: enough questions per level, and `question_sources.md` updated with each question's lecture and slide.

## Decisions log

| Date | Decision | By |
|---|---|---|
| 02.12.2026 | Four subtasks T2.7.1-T2.7.4 (8 questions each), planned ranges Q1-Q8, Q9-Q16, Q17-Q24, Q25-Q32; Q33-Q36 additional | Team request, recorded on PR #29 |
| 02.12.2026 | Centralized integration: members send their questions to Fawzi, who integrates and commits them; no per-member GitHub commits required | Team-reported |
| 02.12.2026 | All four subtasks reported complete (each member sent eight questions to Fawzi). Not verified against the bank: the submitted questions haven't been supplied or integrated | Team-reported |
