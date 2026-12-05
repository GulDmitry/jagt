package dev.jagt.orchestrator.adapter.assistant;

import static dev.jagt.orchestrator.adapter.assistant.TestHeadlessClaudeBuilder.headlessClaude;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.adapter.agent.ClaudeProperties;
import dev.jagt.orchestrator.config.AssistantProperties;
import dev.jagt.orchestrator.port.assistant.RoundReviewer;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class HeadlessClaudeRoundReviewerTest {

  @TempDir private Path worktree;

  @ParameterizedTest
  @CsvSource({"CHECKER,false", "DECIDER,true"})
  void grantsNoWriteToolAndOffersPressOnlyToDecidersWhenRoundIsRead(
      RoundReviewer.Round.Reader reader, boolean offersPress) {
    FakeProcesses runner =
        new FakeProcesses().answering(new Processes.Result(0, "{\"structured_output\":{}}", ""));
    HeadlessClaudeRoundReviewer reviewer =
        new HeadlessClaudeRoundReviewer(
            headlessClaude().build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class)),
            ClaudeProperties.defaults(),
            AssistantProperties.empty());

    reviewer.review(new RoundReviewer.Round("", "Read the round.", List.of(worktree), "", reader));

    List<String> argv = runner.command();
    assertThat(argv.get(argv.indexOf("--json-schema") + 1).contains("\"press\""))
        .isEqualTo(offersPress);
    assertThat(argv.get(argv.indexOf("--tools") + 1)).isEqualTo("Read,Grep,Glob,Bash");
    assertThat(argv.subList(argv.indexOf("--allowedTools"), argv.size()))
        .contains("Bash(git diff:*)", "Bash(git log:*)")
        .noneMatch(tool -> tool.startsWith("Write") || tool.startsWith("Edit"))
        .noneMatch(tool -> tool.startsWith("Bash(git push") || tool.startsWith("Bash(curl"));
    assertThat(argv.subList(argv.indexOf("--disallowedTools"), argv.indexOf("--allowedTools")))
        .contains("Write", "Edit", "Bash(git push:*)", "Bash(git commit:*)");
  }
}
