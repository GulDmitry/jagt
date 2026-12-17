package dev.jagt.orchestrator.startup;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.StartupCheck;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The places jagt itself owns. A state file it cannot write is found on the first task, not here.
 */
@Component
@RequiredArgsConstructor
public class WorkspaceCheck implements StartupCheck {

  private static final String DATA = "orchestrator.data";
  private static final String STATE_FILE = "orchestrator.state-file";

  private final OrchestratorPaths paths;
  private final AgentFiles agentRuntime;

  @Override
  public List<Problem> problems() {
    return Stream.of(rootProblem(), dataProblem(), stateFileProblem())
        .flatMap(Optional::stream)
        .toList();
  }

  private Optional<Problem> rootProblem() {
    if (Files.isDirectory(paths.root())) {
      return Optional.empty();
    }
    return Optional.of(
        new Problem(
            "orchestrator.root",
            "orchestrator.root " + paths.root() + " is not a directory (ORCHESTRATOR_ROOT)."));
  }

  private Optional<Problem> dataProblem() {
    Path data = paths.layout().data();
    if (!Files.isDirectory(data)) {
      return Optional.of(
          new Problem(
              DATA,
              DATA
                  + " "
                  + data
                  + " is not a directory and could not be created (ORCHESTRATOR_DATA)."));
    }
    if (Files.isWritable(data)) {
      return Optional.empty();
    }
    return Optional.of(
        new Problem(DATA, DATA + " " + data + " is not writable, so jagt could write nothing."));
  }

  private Optional<Problem> stateFileProblem() {
    Path stateFile = paths.layout().stateFile();
    Path stateDir = stateFile.getParent();
    if (stateDir != null && !Files.isDirectory(stateDir)) {
      return Optional.of(
          new Problem(
              STATE_FILE,
              "orchestrator.state-file " + stateFile + ": " + stateDir + " is not a directory."));
    }
    if (stateDir != null && !Files.isWritable(stateDir)) {
      return Optional.of(
          new Problem(
              STATE_FILE,
              "orchestrator.state-file "
                  + stateFile
                  + ": "
                  + stateDir
                  + " is not writable, so no task could ever be recorded."));
    }
    if (Files.exists(stateFile) && !Files.isWritable(stateFile)) {
      return Optional.of(
          new Problem(STATE_FILE, "orchestrator.state-file " + stateFile + " is not writable."));
    }
    return Optional.empty();
  }

  /**
   * A data folder inside a checkout holding the agent's rule files: a session in a task worktree
   * there loads them, and the checkout's hooks, as the task's own.
   */
  @Override
  public List<Problem> notes() {
    Path data = paths.layout().data();
    for (Path dir = data.getParent(); dir != null; dir = dir.getParent()) {
      if (Files.exists(dir.resolve(".git")) && holdsAgentFile(dir)) {
        return List.of(
            new Problem(
                DATA,
                DATA
                    + " "
                    + data
                    + " lies inside the checkout "
                    + dir
                    + ", whose agent rule files every task session there loads; set "
                    + DATA
                    + " (ORCHESTRATOR_DATA) to a folder outside it."));
      }
    }
    return List.of();
  }

  private boolean holdsAgentFile(Path dir) {
    return agentRuntime.projectAgentFiles().stream()
        .anyMatch(name -> Files.exists(dir.resolve(name)));
  }
}
