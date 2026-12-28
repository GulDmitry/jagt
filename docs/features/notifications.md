# Notifications
[← Features](../features.md) · Each line names one thing jagt does when it tells a point, and links to the requirement that defines it.

## Notification routing · [spec](../../openspec/specs/notification-routing/spec.md)
- **Notifications routed per point** — `notifications.channels`/`.points` route each point of a task's life to a channel, once, with your own text.
  [spec](../../openspec/specs/notification-routing/spec.md#requirement-a-point-is-routed-to-the-channels-jagtyml-lists-told-once-per-key)
- **Teams channel** — A `teams` channel posts a point as an Adaptive Card to a Workflows webhook, its links as buttons.
  [spec](../../openspec/specs/notification-routing/spec.md#requirement-a-teams-channel-posts-an-adaptive-card-to-a-workflows-webhook)
- **Model channel** — A `model` channel gives a point and its placeholders to your prompt as JSON and reads one JSON answer back.
  [spec](../../openspec/specs/notification-routing/spec.md#requirement-a-model-channel-runs-its-prompt-on-the-headless-model-run)
- **Delivery kept until settled** — A delivery is due until its answer settles it, survives a restart and marks the board head when it fails.
  [spec](../../openspec/specs/notification-routing/spec.md#requirement-a-delivery-is-recorded-due-and-settled-by-its-answer)
- **Test message** — `notify <channel>` sends one test point to a channel and shows its answer.
  [spec](../../openspec/specs/notification-routing/spec.md#requirement-a-board-verb-sends-a-test-point-to-one-channel)
