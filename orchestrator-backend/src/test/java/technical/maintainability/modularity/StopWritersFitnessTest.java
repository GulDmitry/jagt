package technical.maintainability.modularity;

import static org.assertj.core.api.Assertions.assertThat;

import fitness.core.Direction;
import fitness.core.FitnessFunction;
import fitness.core.Project;
import fitness.core.Threshold;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StopWritersFitnessTest {

  private static final FitnessFunction FUNCTION =
      new FitnessFunction(
          "stop-has-writer-and-end",
          "technical.maintainability.modularity",
          FitnessFunction.FITNESS_ENGINE,
          "count",
          new Threshold(Direction.MAX, 0),
          Map.of(),
          null,
          Map.of());

  @Test
  @Tag("scenario:infra-wait/a-stop-with-no-writer")
  void namesClassBuildingStopOutsideItsTriggersRow(@TempDir Path backend) throws IOException {
    Path usecase = Files.createDirectories(backend.resolve("usecase/src/main/java/job"));
    Files.writeString(
        usecase.resolve("Eager.java"),
        """
        class Eager {
          void trip(TaskStops stops) {
            stops.stop(
                taskId,
                TaskStop.Trigger.ROUNDS,
                "again");
          }
        }
        """);

    List<String> items =
        new StopWritersFitness()
            .measure(FUNCTION, new Project(backend, "", List.of("all"), Map.of(), Map.of()))
            .items();

    assertThat(items)
        .contains("ROUNDS: Eager builds it outside the trigger's row")
        .contains("ROUNDS: its row names LoopBreaker, which does not build it");
  }

  @Test
  @Tag("scenario:infra-wait/a-stop-with-no-writer")
  void namesNoTriggerWhoseRowClassBuildsItThroughItsStopRow(@TempDir Path backend)
      throws IOException {
    Path review = Files.createDirectories(backend.resolve("core/src/main/java/review"));
    Files.writeString(
        review.resolve("LoopBreaker.java"),
        """
        class LoopBreaker {
          Object stalled() {
            return StopRow.STALLED.due("same");
          }
        }
        """);

    List<String> items =
        new StopWritersFitness()
            .measure(FUNCTION, new Project(backend, "", List.of("all"), Map.of(), Map.of()))
            .items();

    assertThat(items)
        .noneMatch(item -> item.startsWith("STALLED:"))
        .contains("SHIPS: its row names LoopBreaker, which does not build it");
  }

  @Test
  @Tag("scenario:infra-wait/a-stop-with-no-writer")
  void namesClassBuildingTheTriggerOfStopRowWithoutIt(@TempDir Path backend) throws IOException {
    Path review = Files.createDirectories(backend.resolve("core/src/main/java/review"));
    Files.writeString(
        review.resolve("LoopBreaker.java"),
        """
        class LoopBreaker {
          Object stalled() {
            return new StopDue(TaskStop.Trigger.STALLED, "same");
          }
        }
        """);

    List<String> items =
        new StopWritersFitness()
            .measure(FUNCTION, new Project(backend, "", List.of("all"), Map.of(), Map.of()))
            .items();

    assertThat(items).contains("STALLED: LoopBreaker builds it without its StopRow");
  }

  @Test
  @Tag("scenario:infra-wait/a-stop-with-no-writer")
  void namesNoStopRowTriggerStepPolicyBuildsByLiteral(@TempDir Path backend) throws IOException {
    Path flow = Files.createDirectories(backend.resolve("core/src/main/java/flow"));
    Files.writeString(
        flow.resolve("StepPolicy.java"),
        "class StepPolicy { Object a() { return new StopDue(Trigger.PACE, \"x\"); } }");

    List<String> items =
        new StopWritersFitness()
            .measure(FUNCTION, new Project(backend, "", List.of("all"), Map.of(), Map.of()))
            .items();

    assertThat(items).noneMatch(item -> item.contains("without its StopRow"));
  }

  @Test
  @Tag("scenario:infra-wait/a-stop-with-no-writer")
  void namesClassBuildingTaskStopOutsideStepPolicy(@TempDir Path backend) throws IOException {
    Path usecase = Files.createDirectories(backend.resolve("usecase/src/main/java/job"));
    Files.writeString(
        usecase.resolve("Eager.java"),
        """
        class Eager {
          Object stalled() {
            return new TaskStop(TaskStop.Trigger.STALLED, now, "same");
          }
        }
        """);

    List<String> items =
        new StopWritersFitness()
            .measure(FUNCTION, new Project(backend, "", List.of("all"), Map.of(), Map.of()))
            .items();

    assertThat(items).contains("Eager builds a TaskStop outside StepPolicy");
  }

  @Test
  @Tag("scenario:infra-wait/a-stop-with-no-writer")
  void namesNoClassBuildingTaskStopInStepPolicyOrTheRecordItself(@TempDir Path backend)
      throws IOException {
    Path flow = Files.createDirectories(backend.resolve("core/src/main/java/flow"));
    Files.writeString(
        flow.resolve("StepPolicy.java"),
        "class StepPolicy { Object stop() { return new TaskStop(trigger, at, evidence); } }");
    Files.writeString(
        flow.resolve("TaskStop.java"),
        "record TaskStop() { TaskStop with() { return new TaskStop(trigger, at, evidence); } }");

    List<String> items =
        new StopWritersFitness()
            .measure(FUNCTION, new Project(backend, "", List.of("all"), Map.of(), Map.of()))
            .items();

    assertThat(items).noneMatch(item -> item.contains("builds a TaskStop"));
  }

  @Test
  @Tag("scenario:infra-wait/an-ending-nobody-reads")
  void namesEndingNoClassReadsOutsideTheTriggerDefinition(@TempDir Path backend)
      throws IOException {
    Path stop = Files.createDirectories(backend.resolve("core/src/main/java/stop"));
    Files.writeString(
        stop.resolve("TaskStop.java"), "enum Trigger { A(Ends.LIFT, Ends.HOST_READ) }");
    Files.writeString(
        stop.resolve("StopEndings.java"), "class StopEndings { Ends e = Ends.HOST_READ; }");

    List<String> items =
        new StopWritersFitness()
            .measure(FUNCTION, new Project(backend, "", List.of("all"), Map.of(), Map.of()))
            .items();

    assertThat(items)
        .contains("LIFT: no class reads it")
        .doesNotContain("HOST_READ: no class reads it");
  }
}
