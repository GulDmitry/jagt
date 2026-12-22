package dev.jagt.orchestrator.adapter.assistant;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.CommandAssistant;
import dev.jagt.orchestrator.protocol.CommandRead;
import dev.jagt.orchestrator.protocol.Schema;
import dev.jagt.orchestrator.protocol.Schema.Need;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class HeadlessClaudeCommandAssistant implements CommandAssistant {

  /** Mapping text to a command reads nothing and must feel like typing. */
  private static final Duration TIMEOUT = Duration.ofSeconds(90);

  private static final Duration NAMING_TIMEOUT = Duration.ofSeconds(60);

  private final ToolLessRead read;

  @Override
  public Answer<CommandProposal> mapCommand(@Nullable String prompt, Menu menu) {
    if (prompt == null || prompt.isBlank()) {
      return Answer.unavailable();
    }
    return read.ask(
            prompt,
            CommandRead.schemaFor(menu.commands(), menu.tasks()).json(),
            "command mapping",
            AssistantCallKind.COMMAND_MAP,
            TIMEOUT)
        .map(n ->
            new CommandProposal(
                n.path("command").asString(""),
                n.path("task").asString(""),
                n.path("ticket").asString(""),
                n.path("reason").asString("")));
  }

  @Override
  public Answer<String> nameBranch(@Nullable String prompt) {
    if (prompt == null || prompt.isBlank()) {
      return Answer.unavailable();
    }
    return read.ask(
            prompt,
            Schema.answer().field("words", "string", Need.REQUIRED, null).json(),
            "branch name",
            AssistantCallKind.BRANCH_NAME,
            NAMING_TIMEOUT)
        .map(n -> n.path("words").asString(""));
  }
}
