package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

@Tag("scenario:task-flow/a-recorded-trail-replays")
class TaskReducerTrailReplayTest {

  private final ObjectMapper mapper = new JsonMapper();

  static Stream<Path> trails() throws IOException, URISyntaxException {
    Path corpus = Path.of(TaskReducerTrailReplayTest.class.getResource("/trails").toURI());
    try (Stream<Path> files = Files.list(corpus)) {
      return files.sorted().toList().stream();
    }
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("trails")
  void replaysToItsRecordedOutcomes(Path trail) throws Exception {
    List<AppliedMove> applied = new ArrayList<>();
    TaskReducer reducer =
        new TaskReducer(
            new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, applied::add);
    List<String> lines = Files.readAllLines(trail);
    TaskState task =
        TaskStateBuilder.of("api", "/wt", TaskStatus.NEW)
            .ticket(tb -> tb.alias(mapper.readTree(lines.getFirst()).get("alias").asString()))
            .build();

    for (int index = 0; index < lines.size(); index++) {
      JsonNode line = mapper.readTree(lines.get(index));
      TaskMove move = mapper.treeToValue(line.get("move"), TaskMove.class);
      applied.clear();

      task = reducer.reduce(task, move, null, false, line.get("at").asLong());

      String at = trail.getFileName() + ", move " + (index + 1) + ": " + move;
      assertThat(task.standing().status().name())
          .as(at)
          .isEqualTo(line.get("expect").get("status").asString());
      assertThat(applied.isEmpty())
          .as(at)
          .isNotEqualTo(line.get("expect").get("applied").asBoolean());
    }
  }
}
