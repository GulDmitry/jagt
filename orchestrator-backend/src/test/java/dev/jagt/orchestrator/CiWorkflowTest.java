package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.yaml.snakeyaml.Yaml;

class CiWorkflowTest {

  private static final Path CODEQL = Path.of("../.github/workflows/codeql.yml");

  private static final Path GATES = Path.of("build-logic/src/main/groovy/jagt.suites.gradle");

  @Nested
  class WorkflowTriggers {
    @Test
    void startsOnGithubOnlyOnPushPullRequestAndDispatch() {
      assertThat(CiWorkflow.githubTriggers())
          .containsExactlyInAnyOrder("push", "pull_request", "workflow_dispatch");
    }

    @Test
    void startsOnGitlabOnlyOnPushMergeRequestScheduleAndTag() {
      assertThat(CiWorkflow.gitlabText())
          .contains("$CI_PIPELINE_SOURCE == \"push\"")
          .contains("$CI_PIPELINE_SOURCE == \"merge_request_event\"")
          .contains("$CI_PIPELINE_SOURCE == \"schedule\"")
          .doesNotContain("\"web\"")
          .doesNotContain("\"api\"");
    }

    @Test
    void runsTheHeavyJobOnPullRequestsAndDispatchesButNeverOnPushes() {
      assertThat(String.valueOf(Objects.requireNonNull(CiWorkflow.jobs().get("heavy")).get("if")))
          .startsWith("github.event_name != 'push' && ");
    }

    @ParameterizedTest
    @ValueSource(strings = {"test", "heavy", "stand", "audit", "install"})
    void runsOneJobAloneWhenTheDispatchNamesIt(String job) {
      assertThat(String.valueOf(Objects.requireNonNull(CiWorkflow.jobs().get(job)).get("if")))
          .contains("(!inputs.job || inputs.job == '" + job + "')");
      assertThat(SourceRoots.read(Path.of("../.github/workflows/ci.yml")))
          .contains("  workflow_dispatch:\n    inputs:\n      job:");
    }

    @Test
    void startsNoCiRunOnTagsSoNobodyPublishesByPushingOne() {
      assertThat(SourceRoots.read(Path.of("../.github/workflows/ci.yml")))
          .doesNotContainPattern("(?m)^\\s+tags:")
          .doesNotContain("refs/tags/v");
    }

    @ParameterizedTest
    @ValueSource(strings = {"stand", "e2e", "properties", "scan", "install"})
    void runsOneNightlyJobAloneWhenTheDispatchNamesIt(String job) {
      assertThat(
              String.valueOf(Objects.requireNonNull(CiWorkflow.nightlyJobs().get(job)).get("if")))
          .isEqualTo("(!inputs.job || inputs.job == '" + job + "')");
    }

    @Test
    void letsTheNightlyBeStartedByHand() {
      assertThat(SourceRoots.read(Path.of("../.github/workflows/nightly.yml")))
          .contains("  workflow_dispatch:");
    }

    @Test
    void startsTheNightlyOffTheHour() {
      assertThat(SourceRoots.read(Path.of("../.github/workflows/nightly.yml")))
          .doesNotContainPattern("cron: '0 ");
    }

    @Test
    void startsCiOnNoScheduleSoThePushDoesNotRunTheNightly() {
      assertThat(SourceRoots.read(Path.of("../.github/workflows/ci.yml")))
          .doesNotContain("schedule")
          .doesNotContain("run-name");
    }
  }

  @Nested
  class PushPermissions {
    @Test
    void runsNoTestJobOnThePushToMain() {
      assertThat(String.valueOf(Objects.requireNonNull(CiWorkflow.jobs().get("test")).get("if")))
          .startsWith("github.event_name != 'push' && ");
    }

    @ParameterizedTest
    @ValueSource(strings = {"stand", "install"})
    void reRunsNoSlowJobOnTheMainPush(String job) {
      assertThat(String.valueOf(Objects.requireNonNull(CiWorkflow.jobs().get(job)).get("if")))
          .contains("github.event_name != 'push'");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ci", "nightly", "base-image", "base-images", "codeql", "scorecard"})
    void setsOneTopLevelPermissionsBlockInEveryWorkflow(String workflow) {
      Map<?, ?> parsed =
          new Yaml().load(SourceRoots.read(Path.of("../.github/workflows/" + workflow + ".yml")));

      assertThat(parsed.get("permissions")).isInstanceOf(Map.class);
    }

    @Test
    void letsTheWorkflowReadTheRepositoryAndNothingElseUnlessItsJobWidensIt() {
      Map<?, ?> parsed = new Yaml().load(SourceRoots.read(Path.of("../.github/workflows/ci.yml")));
      Set<String> widened =
          CiWorkflow.jobs().entrySet().stream()
              .filter(job -> job.getValue().containsKey("permissions"))
              .map(Map.Entry::getKey)
              .collect(Collectors.toSet());

      assertThat(parsed.get("permissions"))
          .isEqualTo(Map.of("contents", "read", "packages", "read"));
      assertThat(widened).containsExactlyInAnyOrder("release", "pages");
    }
  }

  @Nested
  class JobsPerEngine {
    @Test
    void runsExactlyTheFourGroupsAndTheInstallCheckOnGithub() {
      assertThat(CiWorkflow.jobs().keySet())
          .containsExactlyInAnyOrder(
              "test", "heavy", "audit", "stand", "install", "release", "pages");
    }

    @Test
    void runsExactlyTheFourGroupsOnGitlab() {
      assertThat(CiWorkflow.gitlabJobs())
          .containsExactlyInAnyOrder("test", "audit", "heavy", "stand", "release");
    }

    @Test
    void runsTheStandOnEveryEngineForPullRequests() {
      assertThat(
              String.valueOf(
                  Objects.requireNonNull(CiWorkflow.jobs().get("stand")).get("strategy")))
          .contains("github.event_name != 'push' && fromJSON('[\"compose\",\"kind\"]')");
    }

    @ParameterizedTest
    @CsvSource("install, ./gradlew --no-daemon gateInstall")
    void runsEachPullRequestJobAsTheGateLineTheLocalCiRunsToo(String job, String line) {
      assertThat(String.valueOf(Objects.requireNonNull(CiWorkflow.jobs().get(job)).get("steps")))
          .contains("run=" + line);
      assertThat(SourceRoots.read(Path.of("scripts/linux-suite.sh")))
          .contains(job + ") echo '" + line);
    }

    @Test
    void runsTheMacosInstallJobsGateNativelyInTheLocalCi() {
      assertThat(SourceRoots.read(Path.of("scripts/ci-local.sh")))
          .contains("jobs=${*:-test heavy stand stand-kind install install-macos audit codeql}")
          .contains("./gradlew --no-daemon gateInstall");
    }

    @Test
    void runsEveryLinuxJobLocallyWithItsOwnDockerEngineAndUntimedAsOnCi() {
      assertThat(SourceRoots.read(Path.of("scripts/linux-suite.sh")))
          .contains("--privileged")
          .contains("-e CI=true -e ORG_GRADLE_PROJECT_timed=false")
          .contains("dockerd");
    }

    @Test
    void runsTheHeavyJobOnGitlabForMergeRequests() {
      assertThat(CiWorkflow.gitlabText())
          .contains(
              "$CI_PIPELINE_SOURCE == \"schedule\" || $CI_PIPELINE_SOURCE == \"merge_request_even"
                  + "t\""
                  + " || $CI_COMMIT_TAG =~ /^v/");
    }

    @Test
    void runsTheInstallCheckOnLinuxMacAndWindows() {
      String install = Objects.requireNonNull(CiWorkflow.jobs().get("install")).toString();

      assertThat(install)
          .contains("ubuntu-latest")
          .contains("macos-latest")
          .contains("windows-latest")
          .contains("timeout-minutes=");
    }
  }

  @Nested
  class LocalTwin {
    @ParameterizedTest
    @CsvSource({
      "test, test, ./gradlew --no-daemon gateTest",
      "heavy, heavy, scripts/with-linux-desktop.sh ./gradlew --no-daemon gateHeavy",
      "stand, stand, ./gradlew --no-daemon gateStand -Pmodelfree -Pengine=compose -Pdry",
      "stand, stand-kind, ./gradlew --no-daemon gateStand -Pmodelfree -Pengine=kind"
    })
    void runsTheLinuxJobsThroughTheLocalTwinInTheCiImage(String job, String twinJob, String line) {
      assertThat(String.valueOf(Objects.requireNonNull(CiWorkflow.jobs().get(job)).get("steps")))
          .contains("run=scripts/linux-suite.sh " + twinJob);
      assertThat(SourceRoots.read(Path.of("scripts/linux-suite.sh")))
          .contains(twinJob + ") echo '" + line);
    }

    @Test
    void runsEveryLinuxJobsGradleStepThroughTheLocalTwin() {
      List<String> runs =
          Stream.concat(
                  CiWorkflow.jobs().entrySet().stream()
                      .filter(job -> Set.of("test", "heavy", "stand").contains(job.getKey())),
                  CiWorkflow.nightlyJobs().entrySet().stream()
                      .filter(job -> !Set.of("install", "report", "close").contains(job.getKey())))
              .flatMap(
                  job -> ((List<?>) Objects.requireNonNull(job.getValue().get("steps"))).stream())
              .map(step -> ((Map<?, ?>) step).get("run"))
              .filter(Objects::nonNull)
              .map(String::valueOf)
              .filter(run -> run.contains("gradlew") || run.contains("linux-suite"))
              .toList();

      assertThat(runs).isNotEmpty().allMatch(run -> run.startsWith("scripts/linux-suite.sh "));
    }

    @ParameterizedTest
    @ValueSource(strings = {"test", "heavy", "stand"})
    void cachesTheLocalTwinsGradleHomeOnTheRunnerBetweenRuns(String job) {
      String steps =
          String.valueOf(Objects.requireNonNull(CiWorkflow.jobs().get(job)).get("steps"));

      assertThat(steps)
          .contains("path=${{ runner.temp }}/gradle-home")
          .contains("env={JAGT_GRADLE_CACHE=${{ runner.temp }}/gradle-home}");
    }

    @ParameterizedTest
    @ValueSource(strings = {"test", "heavy", "stand"})
    void keepsTheLinuxJobsOffTheContainerAndTheHostDockerSocket(String job) {
      assertThat(Objects.requireNonNull(CiWorkflow.jobs().get(job))).doesNotContainKey("container");
    }

    @Test
    void startsTheComposeStackOnlyOnceTheBoardSuiteHasClosedItsBrowser() {
      assertThat(SourceRoots.read(GATES))
          .containsPattern("tasks.register\\('containerUp'[^}]*mustRunAfter 'boardTest'\n}");
    }
  }

  @Nested
  class GradleCaches {
    @ParameterizedTest
    @ValueSource(strings = {"install", "release"})
    void keepsGradleCachesBetweenRunsByThePinnedSetupGradleOnItsOpenSourceProvider(String job) {
      String steps =
          String.valueOf(Objects.requireNonNull(CiWorkflow.jobs().get(job)).get("steps"));

      assertThat(steps)
          .contains("gradle/actions/setup-gradle@8da46b539cd8fe6ab27ca75128919a18d757604c")
          .contains("cache-provider=external")
          .doesNotContain("cache-provider=basic")
          .doesNotContain("cache-read-only");
    }

    @ParameterizedTest
    @ValueSource(strings = {"../.github/workflows/ci.yml", "../.github/workflows/nightly.yml"})
    void keysEveryCacheExactlyNeverByPrefixFallback(String workflow) {
      assertThat(SourceRoots.read(Path.of(workflow))).doesNotContain("restore-keys");
    }

    @ParameterizedTest
    @ValueSource(strings = {"install", "release"})
    void keysTheNativeJobsGradleCacheByTheBuildFiles(String job) {
      String steps =
          String.valueOf(Objects.requireNonNull(CiWorkflow.jobs().get(job)).get("steps"));

      assertThat(steps)
          .containsPattern(
              "actions/cache@[0-9a-f]{40}, with=\\{path=~/.gradle/caches\\n~/.gradle/wrapper")
          .contains("key=gradle-${{ runner.os }}-${{ github.job }}-${{ hashFiles(");
    }

    @Test
    void keepsTheStandGradleCacheOfEachEngineApart() {
      String steps =
          String.valueOf(Objects.requireNonNull(CiWorkflow.jobs().get("stand")).get("steps"));

      assertThat(steps).contains("${{ github.job }}-${{ matrix.engine }}-${{ hashFiles(");
    }

    @Test
    void restoresTheCodeqlGradleCacheAndSavesItOnlyFromMain() {
      String workflow = SourceRoots.read(CODEQL);

      assertThat(workflow)
          .contains("cache-provider: external")
          .containsPattern("actions/cache/restore@[0-9a-f]{40} # v6")
          .containsPattern("actions/cache/save@[0-9a-f]{40} # v6")
          .contains("&& github.ref == 'refs/heads/main'");
    }
  }

  @Nested
  class RetryAndTimeBudget {
    @ParameterizedTest
    @ValueSource(
        strings = {
          "systemProp.org.gradle.internal.repository.max.tentatives=5",
          "systemProp.org.gradle.internal.repository.initial.backoff=5000",
          "systemProp.org.gradle.internal.network.retry.max.attempts=5",
          "systemProp.org.gradle.internal.network.retry.initial.backOff=5000"
        })
    void retriesRepositoryRequestsFiveTimesWithDoublingWaitsFromFiveSeconds(String property) {
      assertThat(SourceRoots.read(Path.of("gradle.properties"))).contains(property);
    }

    @Test
    void measuresNoTimeOnCi() {
      assertThat(SourceRoots.read(Path.of("../.github/workflows/ci.yml")))
          .doesNotContain("standTimingGate")
          .doesNotContain("github-action-benchmark")
          .doesNotContain("timings-history");
    }

    @Test
    void limitsNoSuiteByTimeAndRecordsNoSuiteTimeOnEitherCiEngine() {
      assertThat(SourceRoots.read(Path.of("../.github/workflows/ci.yml")))
          .contains("  ORG_GRADLE_PROJECT_timed: 'false'");
      assertThat(CiWorkflow.gitlabText()).contains("export ORG_GRADLE_PROJECT_timed=false");
      assertThat(SourceRoots.read(Path.of("build-logic/src/main/groovy/jagt.fitness.gradle")))
          .contains("timed = providers.gradleProperty('timed').map { it != 'false' }.orElse(true)");
      assertThat(SourceRoots.read(Path.of("build-logic/src/main/groovy/jagt.suite-stats.gradle")))
          .contains("if (providers.gradleProperty('timed').getOrElse('true') != 'false') {");
      assertThat(SourceRoots.read(Path.of("fitness/build.gradle")))
          .contains("if (providers.gradleProperty('timed').getOrElse('true') != 'false') {");
    }
  }
}
