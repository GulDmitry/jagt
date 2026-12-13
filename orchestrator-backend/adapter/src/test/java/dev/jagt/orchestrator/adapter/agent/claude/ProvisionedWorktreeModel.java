package dev.jagt.orchestrator.adapter.agent.claude;

import static dev.jagt.orchestrator.adapter.agent.claude.TestClaudeRuntimeBuilder.claudeRuntime;

import dev.jagt.orchestrator.port.agent.AgentWorktree;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

public record ProvisionedWorktreeModel(Path worktree, JsonNode settings) {

  public static ProvisionedWorktreeModel in(Path root) {
    Path worktree = root.resolve("ABC-1-proj");
    worktree.toFile().mkdirs();
    claudeRuntime()
        .build(new FakeClock())
        .provisioning()
        .provisionWorktree(AgentWorktree.of(worktree, root));
    try {
      return new ProvisionedWorktreeModel(
          worktree,
          new JsonMapper()
              .readTree(Files.readString(worktree.resolve(".claude/settings.local.json"))));
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot read " + worktree, e);
    }
  }
}
