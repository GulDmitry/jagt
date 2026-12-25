# Unattended work
[← Features](../features.md) · Each line names one thing jagt does unattended and links to the requirement that defines it.

## Unattended work · [spec](../../openspec/specs/unattended-work/spec.md)
- **Auto-review** — jagt polls an open request for comments, only reading and drafting. Key: `orchestrator.autoReview.enabled`, off by default.
  [spec](../../openspec/specs/unattended-work/spec.md#requirement-the-auto-review-poll-only-reads-and-drafts)
- **Task activity log** — `activity` lists every status change of live and finished tasks, filtered by kind and project; a live line opens it.
  [spec](../../openspec/specs/unattended-work/spec.md#requirement-the-activity-report-is-the-task-activity-log)
- **Stops and what ends them** — Bad endings, the hourly cap, loops, pauses and `stop` halt work until lifted; a repeat lifts on a stronger tier.
  [spec](../../openspec/specs/master/spec.md#requirement-act-stops-itself-after-three-bad-endings)
  [spec](../../openspec/specs/unattended-work/spec.md#requirement-a-task-has-a-ceiling-of-unattended-moves-an-hour)
  [spec](../../openspec/specs/task-stops/spec.md#requirement-jagt-stops-a-task-it-suspects-it-is-looping)
  [spec](../../openspec/specs/cases/spec.md#requirement-what-no-case-names-is-a-miss)
  [spec](../../openspec/specs/task-stops/spec.md#requirement-in-act-the-master-decides-a-stop-for-a-suspected-loop)
  [spec](../../openspec/specs/board-judgement/spec.md#requirement-triage-reads-a-stop-onto-its-hover)
  [spec](../../openspec/specs/task-stops/spec.md#requirement-you-pause-a-started-task)
  [spec](../../openspec/specs/board-verbs/spec.md#requirement-a-board-wide-stop-halts-all-work-until-your-lift)
  [spec](../../openspec/specs/task-stops/spec.md#requirement-a-repeated-failure-lifts-on-the-next-tier)
- **Custom jobs** — `jobs.custom` runs a cron entry as one headless call with the read-only tools you list.
  Its summary shows in the job's row, and tells you through the `custom-job` point when the answer says notify.
  Key: `orchestrator.jobs.custom`.
  [spec](../../openspec/specs/unattended-work/spec.md#requirement-a-custom-job-is-four-keys-in-jagtyml)
- **Refine role** — Off by default.
  [spec](../../openspec/specs/refine/spec.md)
  [spec](../../openspec/specs/refine-requests/spec.md)
  [spec](../../openspec/specs/refine-change/spec.md)
- **Labels on its requests** — `requestLabels` names the labels jagt sets when it opens a request, merges one unasked of change or stops its task.
  [spec](../../openspec/specs/git/spec.md#requirement-jagt-labels-the-requests-it-holds-as-the-project-names)
- **A stop reaches who can end it** — A stop's reason (design, budget, loop …) tells its own point and names the role that ends it.
  [spec](../../openspec/specs/notification-routing/spec.md#requirement-a-stops-reason-one-of-five-picks-its-point-and-names-who-ends-it)
