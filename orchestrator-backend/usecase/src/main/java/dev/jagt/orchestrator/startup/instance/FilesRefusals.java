package dev.jagt.orchestrator.startup.instance;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.port.host.Problem;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

/**
 * What a copy would read or write of the live instance: its data folder, state file and {@code
 * jagt.yml}.
 */
@Component
class FilesRefusals {

  private final CopyProblems copy;
  private final OrchestratorPaths paths;

  FilesRefusals(OrchestratorPaths paths) {
    this.copy = new CopyProblems(paths.instance());
    this.paths = paths;
  }

  List<Problem> problems() {
    if (!copy.applies()) {
      return List.of();
    }
    return Stream.of(dataProblem(), stateFileProblem(), configFileProblem())
        .flatMap(Optional::stream)
        .toList();
  }

  private Optional<Problem> dataProblem() {
    Path data = paths.layout().data();
    Path live = paths.liveData();
    return data.startsWith(live) || live.startsWith(data)
        ? copy.of(
            "orchestrator.data",
            "is " + data + ", the live instance's folder or one inside or around it")
        : Optional.empty();
  }

  private Optional<Problem> stateFileProblem() {
    Path state = paths.layout().stateFile();
    return state.startsWith(paths.liveData())
        ? copy.of(
            "orchestrator.state-file", "is " + state + ", inside the live instance's data folder")
        : Optional.empty();
  }

  private Optional<Problem> configFileProblem() {
    return paths.configFile().equals(paths.root().resolve("jagt.yml"))
        ? copy.of(
            "orchestrator.config-file", "is the live instance's jagt.yml: a copy reads its own")
        : Optional.empty();
  }
}
