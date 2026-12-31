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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SourceCyclesFitnessTest {

  private static final FitnessFunction FUNCTION =
      new FitnessFunction(
          "cycles",
          "technical.maintainability.modularity",
          FitnessFunction.FITNESS_ENGINE,
          "count",
          new Threshold(Direction.MAX, 0),
          Map.of(),
          null,
          Map.of());

  @Test
  void countsPackageCycleClosedByStaticImportOfInlinedConstant(@TempDir Path backend)
      throws IOException {
    Path alpha = backend.resolve("core/src/main/java/app/alpha");
    Path beta = backend.resolve("core/src/main/java/app/beta");
    Files.createDirectories(alpha);
    Files.createDirectories(beta);
    Files.writeString(
        alpha.resolve("Limits.java"),
        """
        package app.alpha;

        public final class Limits {
          public static final int MAX = 3;
        }
        """);
    Files.writeString(
        beta.resolve("Gate.java"),
        """
        package app.beta;

        import static app.alpha.Limits.MAX;

        public final class Gate {
          int limit = MAX;
        }
        """);
    Files.writeString(
        alpha.resolve("Door.java"),
        """
        package app.alpha;

        import app.beta.Gate;

        public final class Door {
          Gate gate;
        }
        """);

    var measurement =
        new PackageCyclesFitness()
            .measure(FUNCTION, new Project(backend, "", List.of("all"), Map.of(), Map.of()));

    assertThat(measurement.items()).containsExactly("cycle: app.alpha <-> app.beta");
  }

  @Test
  void countsClassCycleBetweenTwoClassesOfOnePackageNamingEachOther(@TempDir Path backend)
      throws IOException {
    Path pkg = backend.resolve("usecase/src/main/java/app/job");
    Files.createDirectories(pkg);
    Files.writeString(pkg.resolve("Ping.java"), "package app.job;\nclass Ping { Pong other; }\n");
    Files.writeString(pkg.resolve("Pong.java"), "package app.job;\nclass Pong { Ping other; }\n");
    Files.writeString(pkg.resolve("Lone.java"), "package app.job;\nclass Lone { Ping p; }\n");

    var measurement =
        new ClassCyclesFitness()
            .measure(FUNCTION, new Project(backend, "", List.of("all"), Map.of(), Map.of()));

    assertThat(measurement.items()).containsExactly("cycle: app.job.Ping <-> app.job.Pong");
  }

  @Test
  void countsNoCycleWhenOneClassNamesTheOtherOnlyInCommentAndString(@TempDir Path backend)
      throws IOException {
    Path pkg = backend.resolve("core/src/main/java/app/flow");
    Files.createDirectories(pkg);
    Files.writeString(pkg.resolve("Ping.java"), "package app.flow;\nclass Ping { Pong other; }\n");
    Files.writeString(
        pkg.resolve("Pong.java"),
        "package app.flow;\n// Ping\nclass Pong { String s = \"Ping\"; }\n");

    var measurement =
        new ClassCyclesFitness()
            .measure(FUNCTION, new Project(backend, "", List.of("all"), Map.of(), Map.of()));

    assertThat(measurement.items()).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"\"", "\"\"\"\n"})
  void readsAnyLengthOfStringLiteralWithoutOverflowingTheStack(
      String opening, @TempDir Path backend) throws IOException {
    Path pkg = backend.resolve("core/src/main/java/app/flow");
    Files.createDirectories(pkg);
    Files.writeString(
        pkg.resolve("Ping.java"),
        "package app.flow;\nclass Ping { Pong other; String s = "
            + opening
            + "a".repeat(200_000)
            + opening.strip()
            + "; }\n");
    Files.writeString(pkg.resolve("Pong.java"), "package app.flow;\nclass Pong { Ping other; }\n");

    var measurement =
        new ClassCyclesFitness()
            .measure(FUNCTION, new Project(backend, "", List.of("all"), Map.of(), Map.of()));

    assertThat(measurement.items()).containsExactly("cycle: app.flow.Ping <-> app.flow.Pong");
  }
}
