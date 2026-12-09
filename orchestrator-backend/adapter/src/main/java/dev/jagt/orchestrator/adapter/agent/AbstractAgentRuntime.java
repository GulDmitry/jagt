package dev.jagt.orchestrator.adapter.agent;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.agent.AgentWorktree;
import java.nio.file.Path;
import java.util.OptionalLong;
import org.jspecify.annotations.Nullable;

public abstract class AbstractAgentRuntime implements AgentRuntime {

  @Override
  public Path systemKnowledgeFile(Path worktree) {
    Path file = worktree.resolve(KNOWLEDGE_FILE);
    if (broughtByCheckout(file)) {
      throw new IllegalStateException(
          "Cannot brief the agent: "
              + KNOWLEDGE_FILE
              + " belongs to the repository, and this agent reads no other name.");
    }
    return file;
  }

  @Override
  public final void provisionWorktree(AgentWorktree worktree) {
    wireAgent(worktree);
  }

  /**
   * Answering nothing degrades to the signs jagt can take itself; a guess would be read as
   * certainty.
   */
  @Override
  public OptionalLong lastSessionActivity(Path worktree) {
    return OptionalLong.empty();
  }

  /**
   * The per-agent half of provisioning: MCP config, unattended-run permissions, and an alias for
   * {@link #KNOWLEDGE_FILE} where the CLI reads another filename.
   */
  protected abstract void wireAgent(AgentWorktree worktree);

  protected static boolean broughtByCheckout(Path file) {
    return WorktreeWiring.broughtByCheckout(file);
  }

  protected static void linkStdioProxy(AgentWorktree worktree) {
    WorktreeWiring.linkStdioProxy(worktree);
  }

  protected static String shellQuote(@Nullable String s) {
    return WorktreeWiring.shellQuote(s);
  }

  protected static void write(Path file, String content) {
    WorktreeWiring.write(file, content);
  }
}
