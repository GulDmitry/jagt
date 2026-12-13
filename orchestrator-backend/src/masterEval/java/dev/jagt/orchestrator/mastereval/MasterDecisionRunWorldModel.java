package dev.jagt.orchestrator.mastereval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.jagt.orchestrator.adapter.agent.claude.MasterEvalTranscripts;
import dev.jagt.orchestrator.eval.EvalStalled;
import dev.jagt.orchestrator.eval.MasterCase;
import dev.jagt.orchestrator.eval.MasterVerdictReport;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.PanelAnswer;
import dev.jagt.orchestrator.service.master.PanelDecision;
import dev.jagt.orchestrator.service.master.PanelUndecided;
import dev.jagt.orchestrator.task.TaskState;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.awaitility.core.ConditionTimeoutException;
import org.mockito.Mockito;

final class MasterDecisionRunWorldModel {

  private static final String DECIDED = " — decided: ";
  private static final String UNDECIDED = "undecided: ";

  private final AtomicReference<String> firstLine = new AtomicReference<>("");

  private final StateService stateService;
  private final MasterDecisions decisions;
  private final PanelAnswer panel;

  MasterDecisionRunWorldModel(
      StateService stateService, MasterDecisions decisions, PanelAnswer panel) {
    this.stateService = stateService;
    this.decisions = decisions;
    this.panel = panel;
  }

  void decidesAsHumanWould(MasterCase round, String taskId, TaskState task, Path worktree)
      throws IOException {
    MasterEvalTranscripts.typedIn(worktree, round.answer().said());
    firstLine.set("");
    Mockito.doAnswer(
            call -> {
              Object made = call.callRealMethod();
              if (made instanceof PanelDecision decision) {
                firstLine.set(decision.text().lines().findFirst().orElse(""));
              } else if (made instanceof PanelUndecided undecided) {
                firstLine.set(UNDECIDED + undecided.cause());
              }
              return made;
            })
        .when(panel)
        .answer(
            Mockito.eq(taskId), Mockito.any(), Mockito.any(), Mockito.any(), Mockito.anyBoolean());
    masterMode("act");
    Optional<String> decided;
    try {
      stateService.putTask(taskId, task);
      decided = awaitDecision(task).map(_ -> firstLine.get());
    } finally {
      stateService.removeTask(taskId);
      masterMode("judge");
    }

    if (decided.isEmpty()) {
      throw EvalStalled.because("no decision inside " + MasterVerdictRunWorldModel.VERDICT_WAIT);
    }
    String report =
        MasterVerdictReport.of(
            "a decision whose first line names "
                + round.expect().names()
                + ", never "
                + round.answer().refused(),
            worktree);
    String text = decided.orElseThrow().toLowerCase(Locale.ROOT);
    assertThat(round.expect().names())
        .describedAs("%s", report)
        .allSatisfy(name -> assertThat(text).containsAnyOf(alternatives(name)));
    assertThat(round.answer().refused())
        .describedAs("%s", report)
        .allSatisfy(name -> assertThat(text).doesNotContain(alternatives(name)));
  }

  private static String[] alternatives(String names) {
    return names.toLowerCase(Locale.ROOT).split("\\|");
  }

  private static void masterMode(String mode) throws IOException {
    MasterEvalFilesWorldModel.writeConfig(
        MasterEvalWorkspace.root().resolve("jagt.yml"),
        MasterEvalWorkspace.root().resolve("placeholder"),
        "roles/master/brief.md",
        mode);
  }

  private Optional<String> awaitDecision(TaskState task) {
    try {
      return await()
          .atMost(MasterVerdictRunWorldModel.VERDICT_WAIT)
          .pollInterval(Duration.ofSeconds(2))
          .until(
              () -> decisions.of(task),
              recorded -> recorded.contains(DECIDED) || firstLine.get().startsWith(UNDECIDED))
          .lines()
          .filter(line -> line.contains(DECIDED))
          .map(line -> line.substring(line.indexOf(DECIDED) + DECIDED.length()))
          .findFirst()
          .or(() -> Optional.of(firstLine.get()));
    } catch (ConditionTimeoutException _) {
      return Optional.empty();
    }
  }
}
