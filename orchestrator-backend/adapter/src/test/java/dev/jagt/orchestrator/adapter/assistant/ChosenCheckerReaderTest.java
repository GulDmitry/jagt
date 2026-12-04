package dev.jagt.orchestrator.adapter.assistant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.agent.opencode.OpenCodeProperties;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.CheckerReader;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ChosenCheckerReaderTest {

  private final HeadlessClaudeCheckerReader claude = mock(HeadlessClaudeCheckerReader.class);
  private final OpenCodeCheckerReader opencode = mock(OpenCodeCheckerReader.class);

  @Test
  void readsOnOpenCodeForRoleNamedUnderReads() {
    CheckerReader.Run run =
        new CheckerReader.Run(
            "",
            "check ABC-42",
            Path.of("/wt"),
            "abc123",
            "",
            new CheckerReader.Reach(List.of(), List.of(), Optional.empty()),
            "{}",
            "acceptance");
    Answer<AcceptanceVerdict> local =
        new Answer<>(Optional.of(AcceptanceVerdict.failed("abc123", "local")), TokenUsage.NONE);
    when(opencode.read(run)).thenReturn(local);

    var chosen =
        new ChosenCheckerReader(
            claude,
            opencode,
            new OpenCodeProperties(
                "", "http://127.0.0.1:8080/v1", "qwen-4b", Map.of("acceptance", ""), ""));

    assertThat(chosen.read(run)).isSameAs(local);
  }

  @Test
  void readsOnClaudeForRoleNotNamedUnderReads() {
    CheckerReader.Run run =
        new CheckerReader.Run(
            "",
            "check ABC-42",
            Path.of("/wt"),
            "abc123",
            "",
            new CheckerReader.Reach(List.of(), List.of(), Optional.empty()),
            "{}",
            "acceptance");
    Answer<AcceptanceVerdict> cloud =
        new Answer<>(Optional.of(AcceptanceVerdict.failed("abc123", "cloud")), TokenUsage.NONE);
    when(claude.read(run)).thenReturn(cloud);

    var chosen = new ChosenCheckerReader(claude, opencode, OpenCodeProperties.defaults());

    assertThat(chosen.read(run)).isSameAs(cloud);
  }
}
