package dev.jagt.orchestrator.e2e;

import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.review.AiLine;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import org.jspecify.annotations.Nullable;

record ReviewRoundCase(
    String name,
    @Nullable ReviewFacts round,
    TaskStatus expected,
    String sentence,
    boolean briefed) {

  static List<ReviewRoundCase> matrix() {
    return List.of(
        new ReviewRoundCase(
            "threads awaiting an answer",
            facts(
                false,
                "success",
                List.of(
                    "http://mr/1#note_1\nbot: tighten this\ndev: it is bound",
                    "http://mr/1#note_4\nhuman: rename it")),
            TaskStatus.CI_POLLING,
            "2 thread(s) relayed, checks success",
            true),
        new ReviewRoundCase(
            "a code reviewer's note awaiting an answer",
            facts(
                false,
                "success",
                List.of("http://mr/1#note_7\nreviewer: " + AiLine.TEXT + "\nthis loop never ends")),
            TaskStatus.CI_POLLING,
            "1 thread(s) relayed, checks success",
            true),
        new ReviewRoundCase(
            "red checks, nothing unresolved",
            facts(false, "failed", List.of()),
            TaskStatus.CI_FAILED,
            "0 thread(s) relayed, checks failed",
            true),
        new ReviewRoundCase(
            "green and nothing unresolved",
            facts(false, "success", List.of()),
            TaskStatus.REVIEWED,
            "checks success, nothing unresolved — reviewed; `deploy` or `done`",
            false),
        new ReviewRoundCase(
            "approved by a human",
            facts(true, "success", List.of()),
            TaskStatus.APPROVED,
            "approved, checks success",
            false),
        new ReviewRoundCase(
            "checks still running",
            facts(false, "running", List.of()),
            TaskStatus.CI_POLLING,
            "nothing unresolved yet, not approved — waiting",
            false),
        new ReviewRoundCase(
            "the request cannot be read", null, TaskStatus.CI_POLLING, "error: read failed", false),
        new ReviewRoundCase(
            "the host says there is no such request",
            new ReviewFacts(
                new ReviewFacts.Request(false, false, false, false, 0),
                new ReviewFacts.Pipeline("none", "", ""),
                new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0)),
            TaskStatus.CI_POLLING,
            "no such request",
            false));
  }

  Billed<ReviewFacts> answer() {
    return round == null ? Billed.unreadable() : Billed.read(round, TokenUsage.NONE);
  }

  List<String> threads() {
    return round == null ? List.of() : round.discussion().threads();
  }

  List<String> failingJobs() {
    return round != null && "failed".equals(round.pipeline().status())
        ? List.of("job-1")
        : List.of();
  }

  private static ReviewFacts facts(boolean approved, String pipeline, List<String> threads) {
    return new ReviewFacts(
        new ReviewFacts.Request(true, approved, false, false, 0),
        new ReviewFacts.Pipeline(pipeline, "", ""),
        new ReviewFacts.Discussion(threads, List.of(), List.of(), 0));
  }

  @Override
  public String toString() {
    return name;
  }
}
