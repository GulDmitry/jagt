package dev.jagt.orchestrator.adapter.assistant;

import dev.jagt.orchestrator.adapter.agent.ClaudeProperties;
import dev.jagt.orchestrator.config.AssistantProperties;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer;
import dev.jagt.orchestrator.protocol.read.RoundRead;
import dev.jagt.orchestrator.service.gate.ReadScopes.ReadScope;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnExpression(HeadlessClaude.NOT_REPLAYED)
@RequiredArgsConstructor
public class HeadlessClaudeRoundReviewer {

  private static final Duration TIMEOUT = Duration.ofMinutes(15);
  private final HeadlessClaude headless;
  private final ClaudeProperties claude;
  private final AssistantProperties assistant;

  public Answer<RoundReviewer.Judgement> review(RoundReviewer.Round round) {
    List<String> cmd =
        new ArrayList<>(
            List.of(
                claude.command(),
                round.prompt(),
                "-p",
                "--json-schema",
                RoundRead.schemaFor(round.reader()).json(),
                "--output-format",
                "json",
                // The worktree's settings are the diff's to write, and its hooks would report as
                // the task's session.
                "--setting-sources",
                "user",
                "--no-session-persistence",
                // Off the system prompt, cwd and git status stop making every worktree write its
                // own cache.
                "--exclude-dynamic-system-prompt-sections"));
    if (!round.shared().isBlank()) {
      cmd.addAll(List.of("--append-system-prompt", round.shared()));
    }
    // Any server's search takes free text, so a diff could send it anywhere: none loads unless
    // named.
    List<String> mcpReads = ReadOnlyTools.mcpNamed(assistant.allowedTools());
    String pinned = assistant.mcpConfigFor(AssistantCallKind.MASTER_REVIEW);
    if (mcpReads.isEmpty()) {
      cmd.addAll(List.of("--strict-mcp-config", "--mcp-config", "{\"mcpServers\":{}}"));
    } else if (!pinned.isBlank()) {
      cmd.addAll(List.of("--strict-mcp-config", "--mcp-config", pinned));
    } else {
      cmd.addAll(claude.disabledPluginArguments());
    }
    round.worktrees().stream()
        .skip(1)
        .forEach(dir -> cmd.addAll(List.of("--add-dir", dir.toString())));
    if (!round.model().isBlank()) {
      cmd.addAll(List.of("--model", round.model()));
    }
    ClaudeToolScope scope =
        ClaudeToolScope.of(
            RoundReadTools.SHELL,
            Stream.concat(RoundReadTools.REFUSED_SHELL.stream(), RoundReadTools.BUILDS.stream())
                .toList(),
            RoundReadTools.REFUSED_READ,
            false);
    cmd.addAll(
        List.of("--tools", scope.tools(), "--permission-mode", "dontAsk", "--disallowedTools"));
    cmd.addAll(scope.refuse());
    cmd.addAll(ReadOnlyTools.MCP_WRITES);
    cmd.add("--allowedTools");
    cmd.addAll(scope.allow());
    cmd.addAll(mcpReads);
    List<String> tools = new ArrayList<>(mcpReads);
    tools.add(HeadlessClaude.STRUCTURED_OUTPUT);
    return RoundAnswers.judged(
        headless.run(
            round.worktrees().getFirst(),
            TIMEOUT,
            cmd,
            new ReadScope(round.worktrees(), tools, true),
            AssistantCallKind.MASTER_REVIEW,
            round.worktrees().getFirst().toString()));
  }

  public boolean loadsMcpServer() {
    return !ReadOnlyTools.mcpNamed(assistant.allowedTools()).isEmpty();
  }
}
