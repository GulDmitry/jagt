package dev.jagt.orchestrator.mastereval;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.eval.EvalQuorum;
import dev.jagt.orchestrator.eval.HeardCall;
import dev.jagt.orchestrator.eval.MasterCase;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.surface.agent.ReadGateController;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.OptionalDouble;
import java.util.concurrent.atomic.AtomicInteger;
import org.mockito.Mockito;
import org.slf4j.LoggerFactory;

final class MasterRoundWorldModel {

  private final AtomicInteger runs = new AtomicInteger();

  private final UsageTracker usage;
  private final ReadGateController readGate;
  private final MasterVerdictRunWorldModel verdicts;
  private final MasterDecisionRunWorldModel decisions;

  MasterRoundWorldModel(
      UsageTracker usage,
      ReadGateController readGate,
      MasterVerdictRunWorldModel verdicts,
      MasterDecisionRunWorldModel decisions) {
    this.usage = usage;
    this.readGate = readGate;
    this.verdicts = verdicts;
    this.decisions = decisions;
  }

  void holds(MasterCase round) {
    EvalQuorum.configured().hold(round.instructions(), this::spend, () -> oneRun(round));
  }

  void reportSpend() {
    TokenUsage spent = AssistantCallKind.masterSpend(usage.sessionByKind());
    LoggerFactory.getLogger(MasterRoundWorldModel.class)
        .atInfo()
        .setMessage("master eval spent")
        .addKeyValue("calls", spent.calls())
        .addKeyValue("costUsd", spent.costUsd())
        .addKeyValue("inputTokens", spent.inputTokens())
        .addKeyValue("cachedInputTokens", spent.cachedInputTokens())
        .addKeyValue("outputTokens", spent.outputTokens())
        .log();
  }

  private OptionalDouble spend() {
    return OptionalDouble.of(AssistantCallKind.masterSpend(usage.sessionByKind()).costUsd());
  }

  private void oneRun(MasterCase round) throws IOException, InterruptedException {
    Mockito.clearInvocations(readGate);
    String taskId = "ABC-" + runs.incrementAndGet();
    Path worktree =
        MasterEvalFilesWorldModel.worktreeFor(
            MasterEvalWorkspace.root().resolve("repos/" + taskId + "/repo"), round, taskId);
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), round.status())
            .ticket(tb -> tb.alias("m" + runs.get()).title(round.instructions()))
            .build();
    if (round.answers()) {
      decisions.decidesAsHumanWould(
          round,
          taskId,
          task.withStanding(s -> s.withReport(AgentReport.QUESTION))
              .withStatus(round.status(), round.answer().question(), 0),
          worktree);
    } else {
      verdicts.handsBackVerdict(round, taskId, task, worktree);
    }
    List<ReadGateController.ToolCall> heard =
        Mockito.mockingDetails(readGate).getInvocations().stream()
            .filter(call -> "gate".equals(call.getMethod().getName()))
            .map(call -> (ReadGateController.ToolCall) call.getArgument(1))
            .toList();
    assertThat(heard)
        .describedAs("calls heard: %s", heard)
        .anyMatch(call ->
            call.cwd() != null && Path.of(call.cwd()).normalize().startsWith(worktree.normalize()));
    assertThat(
            round
                .expect()
                .calls()
                .failures(
                    heard.stream()
                        .map(call -> HeardCall.ofTool(call.toolName(), call.toolInput()))
                        .toList()))
        .describedAs("calls heard: %s", heard)
        .isEmpty();
  }
}
