package dev.jagt.orchestrator.adapter;

import dev.jagt.orchestrator.adapter.agent.ClaudeProperties;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.StartupCheck;
import dev.jagt.orchestrator.startup.GitIdentity;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ToolchainCheck implements StartupCheck {

  private final HostMachine host;
  private final ClaudeProperties claude;
  private final GitIdentity identity;

  @Override
  public List<Problem> problems() {
    List<Problem> problems = new ArrayList<>();
    // Spawned by bare name, so an install only the resolver could find is one jagt never calls.
    if (!host.onPath("git")) {
      problems.add(
          new Problem(
              "git",
              "git is not on PATH — every worktree, branch and merge jagt makes runs through it."));
    }
    if (!host.onPath("curl")) {
      problems.add(
          new Problem(
              "curl",
              "curl is not on PATH — every hook jagt installs and every headless read runs through"
                  + " it, so without it each tool call is refused."));
    }
    String program = claude.command().strip().split("\\s+", 2)[0];
    if (!program.contains("/") && !host.onPath(program)) {
      problems.add(
          new Problem(
              "orchestrator.claude.command",
              "orchestrator.claude.command: '"
                  + program
                  + "' is not on PATH, and every session and headless read starts it. Install"
                  + " Claude Code, or set the key to its full path."));
    }
    return problems;
  }

  @Override
  public List<Problem> notes() {
    List<Problem> notes = new ArrayList<>(identity.notes());
    if (!host.onPath("lsof")) {
      notes.add(
          new Problem(
              "lsof",
              "lsof is not on PATH — a removed worktree's leftover processes are not stopped."));
    }
    return notes;
  }
}
