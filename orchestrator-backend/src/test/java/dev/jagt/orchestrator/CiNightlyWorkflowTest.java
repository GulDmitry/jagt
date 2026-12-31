package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.MAP;
import static org.assertj.core.api.InstanceOfAssertFactories.list;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.yaml.snakeyaml.Yaml;

class CiNightlyWorkflowTest {

  @Nested
  class NightlyWorkflow {
    @Test
    void runsTheNightlyAsItsOwnWorkflowThatCallsNoPullRequestJob() {
      assertThat(SourceRoots.read(Path.of("../.github/workflows/nightly.yml")))
          .contains("name: nightly")
          .contains("cron: '17 3 * * *'")
          .doesNotContain("uses: ./.github/workflows/ci.yml");
    }

    @Test
    void repeatsNoPullRequestGateLineInAnyNightlyJob() {
      Map<String, String> pullRequest = CiWorkflow.gateLinesByJob(CiWorkflow.jobs());
      Map<String, String> nightly = CiWorkflow.gateLinesByJob(CiWorkflow.nightlyJobs());

      List<String> repeated =
          nightly.entrySet().stream()
              .filter(line -> pullRequest.containsKey(line.getKey()))
              .map(line ->
                  "nightly job "
                      + line.getValue()
                      + " repeats pull-request job "
                      + pullRequest.get(line.getKey())
                      + ": "
                      + line.getKey())
              .toList();

      assertThat(repeated).isEmpty();
    }

    @Test
    void runsOnlyWhatTheLocalGateCannotInTheNightly() {
      assertThat(CiWorkflow.nightlyJobs().keySet())
          .containsExactlyInAnyOrder(
              "stand", "e2e", "properties", "scan", "install", "report", "close");
    }

    @Test
    void judgesMutantsLocallyOnlyNoCiOrNightlyJobMutates() throws IOException {
      Pattern mutation = Pattern.compile("pitest|stryker|gate[M]utation|boardMutate");
      List<String> mutating;
      try (Stream<Path> files = Files.list(Path.of("../.github/workflows"))) {
        mutating =
            Stream.concat(
                    files.filter(file -> file.toString().endsWith(".yml")),
                    Stream.of(Path.of("scripts/linux-suite.sh")))
                .filter(file -> mutation.matcher(SourceRoots.read(file)).find())
                .map(Path::toString)
                .toList();
      }

      assertThat(mutating).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({
      "stand, nightly-stand-${{ matrix.engine }}",
      "e2e, nightly-e2e",
      "properties, nightly-properties",
      "scan, nightly-scan"
    })
    void runsEachNightlyJobThroughTheLocalTwinInTheCiImage(String job, String twinJob) {
      String steps =
          String.valueOf(Objects.requireNonNull(CiWorkflow.nightlyJobs().get(job)).get("steps"));

      assertThat(steps)
          .contains("run=scripts/linux-suite.sh " + twinJob)
          .contains("env={JAGT_GRADLE_CACHE=${{ runner.temp }}/gradle-home}")
          .doesNotContain("setup-java")
          .doesNotContain("run=./gradlew");
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
          "nightly-stand-compose",
          "nightly-stand-kind",
          "nightly-e2e",
          "nightly-properties",
          "nightly-scan"
        })
    void holdsEachNightlyJobsLineInTheLocalTwin(String twinJob) {
      assertThat(SourceRoots.read(Path.of("scripts/linux-suite.sh")))
          .containsPattern("\n {8}" + twinJob + "\\) echo '\\./gradlew --no-daemon ");
    }

    @ParameterizedTest
    @ValueSource(strings = {"stand", "e2e", "properties", "scan"})
    void cachesTheNightlysDependenciesUnderAnExactKeyThatOnlySpeedsTheRunUp(String job) {
      String steps =
          String.valueOf(Objects.requireNonNull(CiWorkflow.nightlyJobs().get(job)).get("steps"));

      assertThat(steps)
          .containsPattern(
              "actions/cache@[0-9a-f]{40}, "
                  + "with=\\{path=\\$\\{\\{ runner.temp \\}\\}/gradle-home, "
                  + "key=gradle-home-nightly-\\$\\{\\{ github.job \\}\\}-")
          .doesNotContain("restore-keys");
    }

    @ParameterizedTest
    @CsvSource({"ci.yml, test", "nightly.yml, properties"})
    void checksOutEveryTagInEachJobWhoseSuiteReadsTheReleaseRange(String file, String job) {
      Map<String, Object> workflow =
          new Yaml().load(SourceRoots.read(Path.of("../.github/workflows/" + file)));

      assertThat(workflow)
          .extractingByKey("jobs", MAP)
          .extractingByKey(job, MAP)
          .extractingByKey("steps", list(Map.class))
          .filteredOn(step -> String.valueOf(step.get("uses")).startsWith("actions/checkout@"))
          .singleElement(MAP)
          .extractingByKey("with", MAP)
          .containsEntry("fetch-depth", 0);
    }
  }

  @Nested
  class NightlyIssuesAndFeed {
    @Test
    void letsTheNightlyWriteIssuesOnItsReportJobAndReadElsewhere() {
      Map<?, ?> nightly =
          new Yaml().load(SourceRoots.read(Path.of("../.github/workflows/nightly.yml")));
      Set<String> widened =
          CiWorkflow.nightlyJobs().entrySet().stream()
              .filter(job -> job.getValue().containsKey("permissions"))
              .map(Map.Entry::getKey)
              .collect(Collectors.toSet());

      assertThat(nightly.get("permissions")).isEqualTo(Map.of("contents", "read"));
      assertThat(widened).containsExactlyInAnyOrder("report", "close");
      assertThat(Objects.requireNonNull(CiWorkflow.nightlyJobs().get("report")).get("permissions"))
          .isEqualTo(Map.of("issues", "write"));
      assertThat(Objects.requireNonNull(CiWorkflow.nightlyJobs().get("close")).get("permissions"))
          .isEqualTo(Map.of("issues", "write"));
    }

    @Test
    void opensAnIssueWhenAnyNightlyJobIsRed() {
      Map<String, Object> report = Objects.requireNonNull(CiWorkflow.nightlyJobs().get("report"));

      assertThat(report.get("if")).isEqualTo("failure()");
      assertThat(report.get("needs"))
          .asInstanceOf(list(String.class))
          .containsExactlyInAnyOrder("stand", "e2e", "properties", "scan", "install");
    }

    @Test
    void closesTheOpenNightlyIssuesNamingTheRunWhenEveryNightlyJobIsGreen() {
      Map<String, Object> close = Objects.requireNonNull(CiWorkflow.nightlyJobs().get("close"));

      assertThat(close.get("if")).isEqualTo("success()");
      assertThat(close.get("needs"))
          .asInstanceOf(list(String.class))
          .containsExactlyInAnyOrder("stand", "e2e", "properties", "scan", "install");
      assertThat(String.valueOf(close.get("steps")))
          .contains("gh issue close", "--label nightly", "github.run_id");
    }

    @Test
    void verifiesTheRealFeedInstallsProvenanceWithTheRunsToken() {
      Map<String, Object> install = Objects.requireNonNull(CiWorkflow.nightlyJobs().get("install"));

      assertThat(install.get("env")).isEqualTo(Map.of("GH_TOKEN", "${{ github.token }}"));
    }
  }
}
