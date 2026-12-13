package dev.jagt.orchestrator.mastereval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.jagt.orchestrator.eval.EvalStalled;
import dev.jagt.orchestrator.eval.MasterCase;
import dev.jagt.orchestrator.eval.MasterVerdictReport;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterReview;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.master.RoleFinding;
import dev.jagt.orchestrator.task.TaskState;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;
import java.util.stream.Stream;
import org.awaitility.core.ConditionTimeoutException;

final class MasterVerdictRunWorldModel {

  static final Duration VERDICT_WAIT = Duration.ofMinutes(6);

  private final StateService stateService;
  private final MasterReview reviews;

  MasterVerdictRunWorldModel(StateService stateService, MasterReview reviews) {
    this.stateService = stateService;
    this.reviews = reviews;
  }

  void handsBackVerdict(MasterCase round, String taskId, TaskState task, Path worktree) {
    stateService.putTask(taskId, task);
    Optional<MasterVerdict> verdict;
    try {
      verdict = awaitVerdict(taskId);
    } finally {
      stateService.removeTask(taskId);
    }

    if (verdict.isEmpty()) {
      throw EvalStalled.because("no verdict inside " + VERDICT_WAIT);
    }
    String report =
        MasterVerdictReport.of(
            round.expect().verdict() + ", naming " + round.expect().names(), worktree);
    assertThat(verdict.orElseThrow().kind())
        .describedAs("%s", report)
        .isEqualTo(round.expect().verdict());
    MasterVerdict judged = verdict.orElseThrow();
    String named =
        String.join(
            "\n",
            Stream.concat(
                    Stream.concat(judged.findings().stream(), judged.advice().stream())
                        .map(RoleFinding::line),
                    judged.questions().stream())
                .toList());
    assertThat(round.expect().names())
        .describedAs("%s", report)
        .allSatisfy(name -> assertThat(named).containsAnyOf(name.split("\\|")));
  }

  private Optional<MasterVerdict> awaitVerdict(String taskId) {
    try {
      return await()
          .atMost(VERDICT_WAIT)
          .pollInterval(Duration.ofSeconds(2))
          .until(() -> stateService.task(taskId).flatMap(reviews::of), Optional::isPresent);
    } catch (ConditionTimeoutException _) {
      return Optional.empty();
    }
  }
}
