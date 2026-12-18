---
name: wj-security-next
description: Prepare the next WebJET security remediation task after a finding is fixed or when asked what to fix next. Read the current audit notebook, select one actionable finding, and save a self-contained prompt for a new chat. Does not implement the next fix.
---

# WebJET security remediation handoff

Use the current checkout and `outputs/security-audit-notes/` as the durable context. The chat's last summary is a starting point; the current register and finding cards determine the recommendation. Respond in the user's language.

## Establish the current result

Read the project's instructions, notebook `README.md`, the main table in `FINDINGS.md`, and the completed finding's latest implementation/verification section. Read `VALIDATION-SUMMARY.md` for remediation priorities, treating its original totals and source claims as historical. Inspect Git status without modifying it. If the notebook is missing, report the missing location instead of inventing findings or starting a new audit.

Distinguish repair status from the original candidate and independent review verdict. Use the README definitions of FIXED, PARTIALLY_FIXED and NEEDS_VALIDATION. Summarize existing test evidence as recorded; reading a test report is not rerunning a test. If the current fix has failing required regressions, incomplete agreed implementation, or contradictory records, make completing/reconciling that finding the next task. Preserve optional runtime gaps without automatically reopening a FIXED narrow scope. Change repair status only when current source and recorded evidence support it; preserve the original evidence and explain any reconciliation.

## Choose one next task

Scan the register, then read the latest independent verdict and open conditions of a small shortlist (usually 2–3 cards). Briefly inspect the relevant current source to verify the chosen decision point still exists. Do not reread all cards, rerun all hash inventories, or start the scanner's exhausted PLAN/NEXT workflow.

Prefer an actionable OPEN finding with an explicit documented invariant, a concrete source decision point, appropriate available regression infrastructure, and bounded change scope. Use the remediation priorities as a guide, balancing impact, certainty and dependencies; do not simply choose the lowest F-ID or assign severity to a source-only hypothesis. Similar modules may reuse test infrastructure without merging distinct findings.

Exclude FIXED and REJECTED findings and work owned by another active chat. Respect documented global exceptions and intentional shared-domain behavior. A source_verified narrow claim does not confirm every original impact or justify changing undecided product policy. If the leading item needs a missing external policy/provider fact, name that dependency and prefer another ready item. If no implementation is ready, select one bounded evidence-gathering task and state exactly what it can decide. If all remaining work is completed or externally blocked, record that state instead of inventing a fix.

## Save the handoff

Write `outputs/security-audit-notes/NEXT-FIX.md` as a replaceable recommendation containing:

- date, checkout, current Git HEAD and working-tree context;
- completed finding's outcome and material verification limits;
- selected F-ID, current repair status, intended invariant, why it is next, and any relevant deferred alternative;
- a self-contained copyable prompt for a new chat in this checkout, with no dependency on conversation history;
- links to the selected card and notebook rules.

The prompt must name one F-ID and specify whether the task is implementation, unfinished verification, or evidence gathering. For implementation, authorize the scoped source/test changes explicitly so the notebook's original static-audit defaults do not prevent the fix. Require rereading the current register/card and adjusting if another chat already completed or owns it. Include the source invariant, relevant entry points, expected behavior, meaningful regression cases (including permitted behavior), and only relevant tests. State execution prerequisites and distinguish unit, real persistence, HTTP and full-login evidence. Use dummy data and authorized local/test infrastructure, preserve unrelated changes and clean up only task-created fixtures/processes; do not authorize deployed-system requests by implication.

Keep changes uncommitted. Follow the notebook's user preference: no per-finding CHANGELOG/ROADMAP entries or public security details. Update the selected card and main register repair-status cell according to README, retaining historical findings and precise limits. Require the final summary to explain what changed, why, evidence actually obtained, and remaining gaps. The prompt ends by requiring `$wj-security-next` to prepare another handoff after recording the outcome, without implementing that next finding or opening another chat. Include the absolute path to this SKILL.md as a fallback if the new chat's skill catalog has not refreshed.

Keep the register as the single authoritative status list; NEXT-FIX.md is a recommendation, not a reservation or new verdict. Do not automatically start another fix, create chats, delegate agents, run target code, or change public documentation while preparing the handoff.

In the final answer, briefly report the current result, recommend the selected next task with a reason, link NEXT-FIX.md, and display its complete copyable prompt. When invoked after an implementation, combine this handoff with that task's final summary instead of replacing the implementation result. If the user requested only the recommendation, keep existing implementation evidence untouched.
