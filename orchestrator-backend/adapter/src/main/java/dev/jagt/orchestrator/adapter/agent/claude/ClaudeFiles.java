package dev.jagt.orchestrator.adapter.agent.claude;

import static dev.jagt.orchestrator.adapter.agent.WorktreeWiring.broughtByCheckout;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * {@code CLAUDE.md} symlinks the shared system-knowledge file, read by Claude under its own name;
 * where the repository ships either name, the briefing goes to the never-versioned {@code
 * CLAUDE.local.md}.
 */
final class ClaudeFiles implements AgentFiles {

  static final String MEMORY_FILE = "CLAUDE.md";
  private static final String LOCAL_MEMORY_FILE = "CLAUDE.local.md";

  @Override
  public Path systemKnowledgeFile(Path worktree) {
    if (rootNamesFree(worktree)) {
      return worktree.resolve(KNOWLEDGE_FILE);
    }
    Path local = worktree.resolve(LOCAL_MEMORY_FILE);
    if (broughtByCheckout(local)) {
      throw new PortFailure(
          "Cannot brief the agent: the repository ships "
              + LOCAL_MEMORY_FILE
              + " as well as its own memory file, so jagt has no name left to write.");
    }
    return local;
  }

  /**
   * The root memory file is jagt's own alias only where the root names were free when it briefed.
   */
  @Override
  public Path briefedFile(Path worktree) {
    return Files.isSymbolicLink(worktree.resolve(MEMORY_FILE))
        ? worktree.resolve(KNOWLEDGE_FILE)
        : worktree.resolve(LOCAL_MEMORY_FILE);
  }

  /**
   * The memory-file names are absent on purpose: jagt only ever takes one the checkout left free.
   */
  @Override
  public List<String> generatedFiles() {
    return List.of(".mcp.json", ".claude/settings.local.json");
  }

  @Override
  public List<String> projectAgentFiles() {
    return List.of(KNOWLEDGE_FILE, MEMORY_FILE);
  }

  @Override
  public List<String> statusExclusions() {
    return List.of(".mcp.json", ".claude/", MEMORY_FILE, LOCAL_MEMORY_FILE);
  }

  /**
   * The pair is one layout: neither the alias nor the file it points at is any use without the
   * other.
   */
  boolean rootNamesFree(Path worktree) {
    return !broughtByCheckout(worktree.resolve(KNOWLEDGE_FILE))
        && !broughtByCheckout(worktree.resolve(MEMORY_FILE));
  }
}
