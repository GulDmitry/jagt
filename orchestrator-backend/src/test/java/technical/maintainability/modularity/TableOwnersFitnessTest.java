package technical.maintainability.modularity;

import static org.assertj.core.api.Assertions.assertThat;

import fitness.core.Direction;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import fitness.core.Threshold;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TableOwnersFitnessTest {

  private static final FitnessFunction FUNCTION =
      new FitnessFunction(
          "table-owners",
          "technical.maintainability.modularity",
          FitnessFunction.FITNESS_ENGINE,
          "count",
          new Threshold(Direction.MAX, 0),
          Map.of(),
          null,
          Map.of());

  @Test
  void namesClassOtherThanOwnerSwitchingOnOwnedSealedType(@TempDir Path backend)
      throws IOException {
    Path flow = Files.createDirectories(backend.resolve("core/src/main/java/flow"));
    Files.writeString(
        flow.resolve("StepPolicy.java"),
        """
        class StepPolicy {
          int of(ProgressStep step) {
            return switch (step) {
              case ProgressStep.SessionTurn turn -> 1;
            };
          }
        }
        """);
    Files.writeString(
        flow.resolve("Pricing.java"),
        """
        class Pricing {
          int of(ProgressStep step) {
            return switch (step) {
              case ProgressStep.SessionTurn turn -> 2;
            };
          }
        }
        """);

    Measurement measurement =
        new TableOwnersFitness()
            .measure(FUNCTION, new Project(backend, "", List.of("all"), Map.of(), Map.of()));

    assertThat(measurement.items())
        .containsExactly("core/src/main/java/flow/Pricing.java decides on ProgressStep");
  }

  @Test
  void namesClassSwitchingOnOwnedEnumValuesOrMappingFromIt(@TempDir Path backend)
      throws IOException {
    Path flow = Files.createDirectories(backend.resolve("usecase/src/main/java/job"));
    Files.writeString(
        flow.resolve("Switching.java"),
        """
        class Switching {
          int of(StopKind kind) {
            return switch (kind) {
              case NONE, PAUSE -> 1;
              default -> 0;
            };
          }
        }
        """);
    Files.writeString(
        flow.resolve("Mapping.java"),
        """
        class Mapping {
          Map<StopKind, String> words = new EnumMap<>(StopKind.class);
        }
        """);
    Files.writeString(
        flow.resolve("Unrelated.java"),
        """
        class Unrelated {
          int of(Color color) {
            return switch (color) {
              case RED, BLUE -> 1;
              default -> 0;
            };
          }
        }
        """);

    Measurement measurement =
        new TableOwnersFitness()
            .measure(FUNCTION, new Project(backend, "", List.of("all"), Map.of(), Map.of()));

    assertThat(measurement.items())
        .containsExactly(
            "usecase/src/main/java/job/Mapping.java decides on StopKind",
            "usecase/src/main/java/job/Switching.java decides on StopKind");
  }

  @Test
  void namesNothingWhenTheOwnedTypeSwitchesOnItself(@TempDir Path backend) throws IOException {
    Path session = Files.createDirectories(backend.resolve("core/src/main/java/session"));
    Files.writeString(
        session.resolve("StopKind.java"),
        """
        enum StopKind {
          NONE,
          LIFT;

          static StopKind of(int ends) {
            return switch (ends) {
              case 0 -> NONE;
              default -> LIFT;
            };
          }

          boolean idle() {
            return switch (this) {
              case NONE -> true;
              case LIFT -> false;
            };
          }
        }
        """);

    Measurement measurement =
        new TableOwnersFitness()
            .measure(FUNCTION, new Project(backend, "", List.of("all"), Map.of(), Map.of()));

    assertThat(measurement.items()).isEmpty();
  }

  @Test
  void namesNothingWhenSwitchSharesLabelsWithOwnedEnumButNeverNamesIt(@TempDir Path backend)
      throws IOException {
    Path job = Files.createDirectories(backend.resolve("usecase/src/main/java/job"));
    Files.writeString(
        job.resolve("Reading.java"),
        """
        class Reading {
          int of(Pipeline pipeline) {
            return switch (pipeline) {
              case NONE -> 1;
              default -> 2;
            };
          }
        }
        """);

    Measurement measurement =
        new TableOwnersFitness()
            .measure(FUNCTION, new Project(backend, "", List.of("all"), Map.of(), Map.of()));

    assertThat(measurement.items()).isEmpty();
  }

  @Test
  void namesNothingWhenSwitchMixesOwnedLabelWithLabelsOfAnotherEnum(@TempDir Path backend)
      throws IOException {
    Path job = Files.createDirectories(backend.resolve("usecase/src/main/java/job"));
    Files.writeString(
        job.resolve("Answering.java"),
        """
        class Answering {
          StopKind last;

          boolean decides(Answer answer) {
            return switch (answer.kind()) {
              case LIFT -> true;
              case RETURN -> false;
              case HUMAN -> false;
            };
          }
        }
        """);

    Measurement measurement =
        new TableOwnersFitness()
            .measure(FUNCTION, new Project(backend, "", List.of("all"), Map.of(), Map.of()));

    assertThat(measurement.items()).isEmpty();
  }

  @Test
  void namesNothingWhenResolvingSwitchesOnTaskMoveAndHostMove(@TempDir Path backend)
      throws IOException {
    Path flow = Files.createDirectories(backend.resolve("core/src/main/java/flow"));
    Files.writeString(
        flow.resolve("Resolving.java"),
        """
        class Resolving {
          int of(TaskMove.Resolvable move) {
            return switch (move) {
              case HostMove.HeadSeen seen -> 1;
              case TaskMove.RepoLeft left -> 2;
            };
          }
        }
        """);

    Measurement measurement =
        new TableOwnersFitness()
            .measure(FUNCTION, new Project(backend, "", List.of("all"), Map.of(), Map.of()));

    assertThat(measurement.items()).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"Budgets", "Reconciler", "Stored"})
  void namesNothingWhenOwnerOfItsOwnStepTableSwitchesOnProgressStep(
      String owner, @TempDir Path backend) throws IOException {
    Path flow = Files.createDirectories(backend.resolve("core/src/main/java/flow"));
    Files.writeString(
        flow.resolve(owner + ".java"),
        """
        class %s {
          int of(ProgressStep step) {
            return switch (step) {
              case ProgressStep.Deploy deploy -> 1;
              case ProgressStep.HostRead read -> 2;
            };
          }
        }
        """
            .formatted(owner));

    Measurement measurement =
        new TableOwnersFitness()
            .measure(FUNCTION, new Project(backend, "", List.of("all"), Map.of(), Map.of()));

    assertThat(measurement.items()).isEmpty();
  }

  @Test
  void namesNothingWhenMasterStopKindsSwitchesOnStopKind(@TempDir Path backend) throws IOException {
    Path role = Files.createDirectories(backend.resolve("core/src/main/java/role"));
    Files.writeString(
        role.resolve("MasterStopKinds.java"),
        """
        class MasterStopKinds {
          boolean asked(StopKind kind) {
            return switch (kind) {
              case LIFT, SESSION_REPORT -> true;
              case NONE, PAUSE -> false;
            };
          }
        }
        """);

    Measurement measurement =
        new TableOwnersFitness()
            .measure(FUNCTION, new Project(backend, "", List.of("all"), Map.of(), Map.of()));

    assertThat(measurement.items()).isEmpty();
  }
}
