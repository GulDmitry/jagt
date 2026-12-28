package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;

import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Section;
import fitness.core.load.ReservedTree;
import fitness.core.run.Evaluation;
import fitness.core.run.Report;
import fitness.junit.FitnessNodes;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FitnessTest {

  @TestFactory
  Stream<DynamicNode> everyRuleOfFitnessYmlHoldsItsNumber() {
    List<DynamicNode> dimensions = FitnessNodes.from(Path.of("../fitness.yml")).toList();

    assertThat(dimensions).isNotEmpty();

    return dimensions.stream();
  }

  @Test
  void everyFitnessClassSitsInThePackageNamedBySomeSectionOfTheReservedTree() {
    List<String> sections = ReservedTree.sections().stream().map(Section::packageName).toList();

    assertThat(
            ServiceLoader.load(Fitness.class).stream().map(found -> found.type().getPackageName()))
        .isNotEmpty()
        .allSatisfy(name -> assertThat(sections).describedAs(name).contains(name));
  }

  @Test
  void theClockRulesScanEverySourceSet() throws IOException {
    List<String> clockRows =
        Files.readAllLines(Path.of("../fitness.yml")).stream()
            .filter(line ->
                line.contains("calls: java.time.Clock.system")
                    || line.contains("calls: java.lang.System.currentTimeMillis"))
            .toList();

    assertThat(clockRows)
        .hasSize(3)
        .allSatisfy(row -> assertThat(row).containsPattern("set: (&clockSet all|\\*clockSet),"));
  }

  @Test
  void sleepAddedToMainBeyondCeilingFailsNamingRow(@TempDir Path root) throws IOException {
    String row =
        Files.readAllLines(Path.of("../fitness.yml")).stream()
            .filter(line -> line.contains("sleep-in-main:"))
            .findFirst()
            .orElseThrow()
            .strip();
    Path source = root.resolve("backend/src/main/java/p/Waits.java");
    Files.createDirectories(source.getParent());
    String sleeps = "%s.sleep(1);\n".formatted("Thread").repeat(5);
    Files.writeString(
        source,
        """
        class Waits {
        void w() throws Exception {
        %s}
        }
        """
            .formatted(sleeps));
    Files.writeString(
        root.resolve("fitness.yml"),
        "schema: 1\nproject: { root: backend, basePackage: p, sourceSets: all }\n"
            + "technical: { maintainability: { testability: { "
            + row
            + " } } }\n");

    Evaluation evaluation = Evaluation.load(root.resolve("fitness.yml"));
    FitnessFunction function = evaluation.config().functions().getFirst();

    assertThat(new Report(function, evaluation.measure(function)).failure())
        .hasValueSatisfying(failure -> assertThat(failure).contains("sleep-in-main", "value 5"));
  }

  @ParameterizedTest
  @CsvSource({
    "Thread, .sleep(1)",
    "TimeUnit.SECONDS, .sleep(1)",
    "new Thread, (task)",
    "Thread, .ofPlatform()",
    "Thread, .ofVirtual()",
    "Thread.start, VirtualThread(task)",
    "@Time, out(5)",
    "assertTime, out(limit)",
    "Executor, Service pool",
    "Executors, .newFixedThreadPool(2)",
    "Completable, Future.runAsync(task)"
  })
  void testWithTimerOrOwnThreadFailsNamingItsFile(String head, String tail, @TempDir Path root)
      throws IOException {
    String row =
        Files.readAllLines(Path.of("../fitness.yml")).stream()
            .filter(line -> line.contains("timing-in-tests:"))
            .findFirst()
            .orElseThrow()
            .strip();
    Path source = root.resolve("backend/src/test/java/p/WaitsTest.java");
    Files.createDirectories(source.getParent());
    Files.writeString(source, "class WaitsTest {\n  Object waits = " + head + tail + ";\n}\n");
    Path config = root.resolve("fitness.yml");
    Files.writeString(
        config,
        """
        schema: 1
        project: { root: backend, basePackage: p, sourceSets: all }
        technical: { maintainability: { testability: { %s } } }
        """
            .formatted(row));

    var loaded = Evaluation.load(config);
    var timing = loaded.config().functions().getFirst();
    var report = new Report(timing, loaded.measure(timing));

    assertThat(report.failure())
        .hasValueSatisfying(
            failure -> assertThat(failure).contains("timing-in-tests", "WaitsTest.java"));
  }

  @Test
  @Tag("scenario:engineering/a-jqwik-property-takes-the-jqwik-tag")
  void propertyTaggedWithJupiterTagFailsNamingItsFile(@TempDir Path root) throws IOException {
    String row =
        Files.readAllLines(Path.of("../fitness.yml")).stream()
            .filter(line -> line.contains("jupiter-tag-on-jqwik-test:"))
            .findFirst()
            .orElseThrow()
            .strip();
    Path source = root.resolve("backend/src/test/java/p/CardProperties.java");
    Files.createDirectories(source.getParent());
    Files.writeString(
        source,
        """
        import net.jqwik.api.Property;
        import org.junit.jupiter.api.Tag;
        class CardProperties {
          @%s
          @Tag("slow")
          void growsNever() {}
        }
        """
            .formatted("Property"));
    Path config = root.resolve("fitness.yml");
    Files.writeString(
        config,
        """
        schema: 1
        project: { root: backend, basePackage: p, sourceSets: all }
        technical: { maintainability: { testability: { %s } } }
        """
            .formatted(row));

    var loaded = Evaluation.load(config);
    var tagRow = loaded.config().functions().getFirst();
    var report = new Report(tagRow, loaded.measure(tagRow));

    assertThat(report.failure())
        .hasValueSatisfying(failure ->
            assertThat(failure).contains("jupiter-tag-on-jqwik-test", "CardProperties.java"));
  }

  @Test
  @Tag("scenario:engineering/a-jqwik-property-takes-the-jqwik-tag")
  void jqwikTagOnPropertyAndJupiterTagOnTestPass(@TempDir Path root) throws IOException {
    String row =
        Files.readAllLines(Path.of("../fitness.yml")).stream()
            .filter(line -> line.contains("jupiter-tag-on-jqwik-test:"))
            .findFirst()
            .orElseThrow()
            .strip();
    Path property = root.resolve("backend/src/test/java/p/CardProperties.java");
    Path unit = root.resolve("backend/src/test/java/p/CardTest.java");
    Files.createDirectories(property.getParent());
    Files.writeString(
        property,
        """
        import net.jqwik.api.Property;
        import net.jqwik.api.Tag;
        class CardProperties {
          @%s
          @Tag("slow")
          void growsNever() {}
        }
        """
            .formatted("Property"));
    Files.writeString(
        unit,
        """
        import org.junit.jupiter.api.Tag;
        import org.junit.jupiter.api.Test;
        class CardTest {
          @Test
          @Tag("slow")
          void grows() {}
        }
        """);
    Path config = root.resolve("fitness.yml");
    Files.writeString(
        config,
        """
        schema: 1
        project: { root: backend, basePackage: p, sourceSets: all }
        technical: { maintainability: { testability: { %s } } }
        """
            .formatted(row));

    var loaded = Evaluation.load(config);
    var tagRow = loaded.config().functions().getFirst();
    var report = new Report(tagRow, loaded.measure(tagRow));

    assertThat(report.failure()).isEmpty();
  }

  @Test
  @Tag("scenario:engineering/an-import-closes-a-cycle")
  void aCycleSwappedForAnotherAtTheSameCountFailsNamingBoth(@TempDir Path root) throws IOException {
    Path alpha = root.resolve("backend/src/main/java/p/alpha/Door.java");
    Path beta = root.resolve("backend/src/main/java/p/beta/Gate.java");
    Files.createDirectories(alpha.getParent());
    Files.createDirectories(beta.getParent());
    Files.writeString(alpha, "package p.alpha;\nimport p.beta.Gate;\nclass Door { Gate gate; }\n");
    Files.writeString(beta, "package p.beta;\nimport p.alpha.Door;\nclass Gate { Door door; }\n");
    Files.createDirectories(root.resolve("fitness-baselines"));
    Files.writeString(
        root.resolve("fitness-baselines/package-cycles.txt"), "cycle: p.gamma <-> p.delta\n");
    Path config = root.resolve("fitness.yml");
    Files.writeString(
        config,
        """
        schema: 1
        project: { root: backend, basePackage: p, sourceSets: all }
        technical: { maintainability: { modularity: { package-cycles: { baseline: true, fitness: PackageCyclesFitness, governs: count, max: 1 } } } }
        """);

    var loaded = Evaluation.load(config);
    var cycles = loaded.config().functions().getFirst();
    var report = new Report(cycles, loaded.measure(cycles));

    assertThat(report.failure())
        .hasValueSatisfying(failure ->
            assertThat(failure)
                .contains(
                    "introduced: cycle: p.alpha <-> p.beta",
                    "resolved, delete its baseline line: cycle: p.gamma <-> p.delta"));
  }

  @Test
  @Tag("scenario:engineering/an-import-closes-a-cycle")
  void theCycleRowsKeepTheirBaseline() throws IOException {
    List<String> cycleRows =
        Files.readAllLines(Path.of("../fitness.yml")).stream()
            .filter(line -> line.contains("package-cycles:") || line.contains("class-cycles:"))
            .toList();

    assertThat(cycleRows).hasSize(2).allSatisfy(row -> assertThat(row).contains("baseline: true"));
  }

  @Test
  void everyBaselineFileBelongsToTheRowOfItsName() throws IOException {
    Set<String> baselined =
        Evaluation.load(Path.of("../fitness.yml")).config().functions().stream()
            .filter(function -> function.baseline().isPresent())
            .map(FitnessFunction::id)
            .collect(Collectors.toSet());

    try (Stream<Path> files = Files.list(Path.of("../fitness-baselines"))) {
      assertThat(files.map(file -> file.getFileName().toString().replace(".txt", "")))
          .isNotEmpty()
          .allSatisfy(id -> assertThat(baselined).contains(id));
    }
  }
}
