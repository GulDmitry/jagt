package dev.jagt.orchestrator.adapter.assistant;

import static dev.jagt.orchestrator.adapter.assistant.TestHeadlessClaudeBuilder.headlessClaude;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.port.assistant.RoutingAssistant.ChangeDraft;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.Map;
import org.junit.jupiter.api.Test;

class HeadlessClaudeProposeChangeTest {

  private static final String CHANGE =
      """
      {"structured_output":{"rootCause":"a guard is missing","test":"GuardTest",
       "files":[{"path":"docs/rules/guard.md","content":"Guard it."},
                {"path":"src/GuardTest.java","content":"class GuardTest {}"}],
       "failure":""}}\
      """;

  private final FakeProcesses runner = new FakeProcesses();
  private final UsageTracker usage = mock(UsageTracker.class);
  private final HeadlessClaudeRoutingAssistant assistant =
      new HeadlessClaudeRoutingAssistant(
          headlessClaude().build(runner, usage, mock(ReadOnlyTools.class)));

  @Test
  void answersWithTheCauseTheTestAndEveryFileTheModelWrote() {
    runner.answering(new Processes.Result(0, CHANGE, ""));

    var answer = assistant.proposeChange("class-a", "Write the change.");

    assertThat(answer.facts())
        .contains(
            new ChangeDraft(
                "a guard is missing",
                "GuardTest",
                Map.of(
                    "docs/rules/guard.md",
                    "Guard it.",
                    "src/GuardTest.java",
                    "class GuardTest {}")));
  }

  @Test
  void answersNothingWhenTheModelNamesWhatStoppedIt() {
    runner.answering(
        new Processes.Result(
            0,
            "{\"structured_output\":{\"rootCause\":\"\",\"test\":\"\",\"files\":[],"
                + "\"failure\":\"no cause found\"}}",
            ""));

    var answer = assistant.proposeChange("class-a", "Write the change.");

    assertThat(answer.facts()).isEmpty();
    assertThat(answer.failure()).isEqualTo("no cause found");
  }

  @Test
  void asksThePromptAsItsTaskAndBooksTheCallUnderItsKind() {
    runner.answering(
        new Processes.Result(
            0,
            "{\"total_cost_usd\":0.2,\"usage\":{\"input_tokens\":9000,\"output_tokens\":300},"
                + CHANGE.substring(1),
            ""));

    assistant.proposeChange("class-a", "Write the change.");

    assertThat(String.join(" ", runner.command())).contains("<task>Write the change.</task>");
    verify(usage).record(AssistantCallKind.REFINE_CHANGE, TokenUsage.ofCall(9_000, 0, 300, 0.2));
  }
}
