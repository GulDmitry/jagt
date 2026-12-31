package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.json.JsonMapper;

class StateServiceGoldenStatesTest {

  private static final Path GOLDEN = Path.of("src/test/resources/state-golden");

  static Stream<Path> goldenStates() throws IOException {
    try (Stream<Path> files = Files.list(GOLDEN)) {
      return files
          .filter(file -> file.getFileName().toString().endsWith(".json"))
          .sorted()
          .toList()
          .stream();
    }
  }

  @ParameterizedTest
  @MethodSource("goldenStates")
  void rewritesEveryGoldenStateUnchanged(Path golden, @TempDir Path root) throws IOException {
    Files.copy(golden, root.resolve("state.json"));
    StateService service = stateService().withRoot(root).build();

    List<Map.Entry<String, TaskState>> tasks = List.copyOf(service.read().tasks().entrySet());
    tasks.forEach(task -> service.removeTask(task.getKey()));
    tasks.forEach(task -> service.putTask(task.getKey(), task.getValue()));

    assertThat(root.resolve("state.json")).hasSameBinaryContentAs(golden);
  }

  @ParameterizedTest
  @MethodSource("goldenStates")
  void readsEveryTaskOfEachGoldenState(Path golden, @TempDir Path root) throws IOException {
    Files.copy(golden, root.resolve("state.json"));

    List<String> read = List.copyOf(stateService().withRoot(root).build().tasks().keySet());

    List<String> written =
        new JsonMapper()
            .readTree(golden).get("tasks").properties().stream().map(Map.Entry::getKey).toList();
    assertThat(read).containsExactlyElementsOf(written);
  }

  @Test
  void holdsGoldenStateOfEveryStatus() throws IOException {
    JsonMapper mapper = new JsonMapper();

    List<TaskStatus> held =
        goldenStates()
            .flatMap(golden -> mapper.readTree(golden).get("tasks").properties().stream())
            .map(task -> TaskStatus.valueOf(task.getValue().get("status").asString()))
            .distinct()
            .toList();

    assertThat(held).containsExactlyInAnyOrder(TaskStatus.values());
  }
}
