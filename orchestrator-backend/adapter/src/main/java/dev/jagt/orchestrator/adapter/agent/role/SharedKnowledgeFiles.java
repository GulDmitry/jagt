package dev.jagt.orchestrator.adapter.agent.role;

import static dev.jagt.orchestrator.adapter.agent.WorktreeWiring.broughtByCheckout;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import java.nio.file.Path;

/** A CLI that reads {@code AGENTS.md} under its own name keeps no files of its own to name. */
public final class SharedKnowledgeFiles implements AgentFiles {

  @Override
  public Path systemKnowledgeFile(Path worktree) {
    Path file = worktree.resolve(KNOWLEDGE_FILE);
    if (broughtByCheckout(file)) {
      throw new PortFailure(
          "Cannot brief the agent: "
              + KNOWLEDGE_FILE
              + " belongs to the repository, and this agent reads no other name.");
    }
    return file;
  }
}
