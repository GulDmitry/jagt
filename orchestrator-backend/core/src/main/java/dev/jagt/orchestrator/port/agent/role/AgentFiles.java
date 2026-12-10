package dev.jagt.orchestrator.port.agent.role;

import java.nio.file.Path;
import java.util.List;

/** Where this CLI keeps its own files and which of them a commit leaves out. */
@FunctionalInterface
public interface AgentFiles {

  /**
   * The cross-agent system-knowledge file written into every worktree; another name is aliased,
   * never copied.
   */
  String KNOWLEDGE_FILE = "AGENTS.md";

  /**
   * Where this agent's system knowledge goes; a name the checkout already uses is the project's
   * own, never taken.
   */
  Path systemKnowledgeFile(Path worktree);

  /**
   * Where the briefing stands in a worktree jagt already provisioned, whose names its own files now
   * take.
   */
  default Path briefedFile(Path worktree) {
    return systemKnowledgeFile(worktree);
  }

  /**
   * Worktree-relative paths {@link AgentProvisioning#provisionWorktree} writes, so a commit of the
   * agent's work leaves them out.
   */
  default List<String> generatedFiles() {
    return List.of();
  }

  /**
   * The files a repository keeps for this agent to read, where a task records a gap the next one
   * would hit.
   */
  default List<String> projectAgentFiles() {
    return List.of(KNOWLEDGE_FILE);
  }

  /**
   * Worktree-relative paths of this agent's own files, in git exclude syntax: a directory ends with
   * {@code /}.
   */
  default List<String> statusExclusions() {
    return List.of();
  }
}
