package dev.jagt.orchestrator.adapter.assistant;

import static dev.jagt.orchestrator.adapter.assistant.TestHeadlessClaudeBuilder.headlessClaude;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.port.assistant.RoutingAssistant.JobReport;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class HeadlessClaudeOwnJobTest {

  private final FakeProcesses runner = new FakeProcesses();
  private final UsageTracker usage = mock(UsageTracker.class);
  private final HeadlessClaudeRoutingAssistant assistant =
      new HeadlessClaudeRoutingAssistant(
          headlessClaude().build(runner, usage, mock(ReadOnlyTools.class)));

  @Test
  void answersWithTheSummaryAndTheNotifyFlagTheModelGave() {
    runner.answering(
        new Processes.Result(
            0,
            "{\"structured_output\":{\"summary\":\"3 stale\",\"notify\":true,\"failure\":\"\"}}",
            ""));

    var answer = assistant.ownJob("sweep", "List stale items.", List.of("mcp__acme_jira"));

    assertThat(answer.facts()).contains(new JobReport("3 stale", true));
  }

  @Test
  void answersNothingWhenTheModelNamesWhatStoppedIt() {
    runner.answering(
        new Processes.Result(
            0,
            "{\"structured_output\":{\"summary\":\"\",\"notify\":false,"
                + "\"failure\":\"acme-jira tool denied\"}}",
            ""));

    var answer = assistant.ownJob("sweep", "List stale items.", List.of("mcp__acme_jira"));

    assertThat(answer.facts()).isEmpty();
    assertThat(answer.failure()).isEqualTo("acme-jira tool denied");
  }

  @Test
  void allowsOnlyTheToolsTheJobListsAndGivesBareServerItsReads() {
    runner.answering(
        new Processes.Result(
            0,
            "{\"structured_output\":{\"summary\":\"ok\",\"notify\":false,\"failure\":\"\"}}",
            ""));

    assistant.ownJob(
        "sweep", "List stale items.", List.of("mcp__acme_jira", "mcp__acme_wiki__page"));

    assertThat(runner.command())
        .contains("mcp__acme_jira__get*", "mcp__acme_jira__search*", "mcp__acme_wiki__page")
        .doesNotContain("mcp__acme_jira");
  }

  @Test
  void asksTheOwnersPromptToTheModelAsItsTask() {
    runner.answering(
        new Processes.Result(
            0,
            "{\"structured_output\":{\"summary\":\"ok\",\"notify\":false,\"failure\":\"\"}}",
            ""));

    assistant.ownJob("sweep", "List stale items.", List.of());

    assertThat(String.join(" ", runner.command())).contains("<task>List stale items.</task>");
  }

  @Test
  @Tag("scenario:unpriced-cost/a-custom-job-is-run")
  void booksTheCallUnderTheCustomJobKind() {
    runner.answering(
        new Processes.Result(
            0,
            """
            {"total_cost_usd":0.06,"usage":{"input_tokens":31000,"output_tokens":40},
             "structured_output":{"summary":"ok","notify":false,"failure":""}}\
            """,
            ""));

    assistant.ownJob("sweep", "List stale items.", List.of());

    verify(usage).record(AssistantCallKind.CUSTOM_JOB, TokenUsage.ofCall(31_000, 0, 40, 0.06));
  }
}
