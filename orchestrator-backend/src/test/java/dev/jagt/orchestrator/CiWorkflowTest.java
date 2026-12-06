package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;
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
  class ReleaseAndMainPush {
    @Test
    void waitsForNoJobBeforeReleasingOnThePushToMain() {
      Map<String, Object> release = Objects.requireNonNull(CiWorkflow.jobs().get("release"));

      assertThat(release.get("needs")).isNull();
      assertThat(release.get("if"))
          .isEqualTo("github.event_name == 'push' && github.ref == 'refs/heads/main'");
    }

    @Test
    void publishesOnlyAfterTheTreeCheckOfTheMergeCommit() {
      String steps =
          String.valueOf(Objects.requireNonNull(CiWorkflow.jobs().get("release")).get("steps"));

      assertThat(steps.indexOf("provenTree")).isPositive().isLessThan(steps.indexOf("gateRelease"));
    }

    @Test
    void publishesFromNoJobButTheRelease() {
      Set<String> publishing =
          CiWorkflow.jobs().entrySet().stream()
              .filter(job -> job.getValue().toString().contains("gh release"))
              .map(Map.Entry::getKey)
              .collect(Collectors.toSet());

      assertThat(publishing).containsExactly("release");
    }

    @Test
    void grantsWritingToTheRepositoryToNoJobButTheRelease() {
      Set<String> writing =
          CiWorkflow.jobs().entrySet().stream()
              .filter(job ->
                  String.valueOf(job.getValue().get("permissions")).contains("contents=write"))
              .map(Map.Entry::getKey)
              .collect(Collectors.toSet());

      assertThat(writing).containsExactly("release");
    }

    @Test
    void deploysPagesInItsOwnJobAfterTheReleaseJobUploadedTheArtifact() {
      Map<String, Map<String, Object>> jobs = CiWorkflow.jobs();
      String release = Objects.requireNonNull(jobs.get("release")).toString();
      Map<String, Object> pages = Objects.requireNonNull(jobs.get("pages"));

      assertThat(release)
          .contains("actions/upload-pages-artifact")
          .doesNotContain("actions/deploy-pages");
      assertThat(pages.get("needs")).isEqualTo("release");
      assertThat(pages.get("if")).isEqualTo("needs.release.outputs.new == 'true'");
      assertThat(String.valueOf(pages.get("permissions")))
          .contains("pages=write")
          .contains("id-token=write");
      assertThat(String.valueOf(pages.get("environment"))).contains("name=github-pages");
      assertThat(pages.toString()).contains("actions/deploy-pages@");
    }

    @Test
    void publishesOnThePushToMainOnlyWhenTheVersionsTagDoesNotExistYet() {
      Map<String, Map<String, Object>> jobs = CiWorkflow.jobs();
      String release = Objects.requireNonNull(jobs.get("release")).toString();

      assertThat(release)
          .contains("printVersion")
          .contains("git ls-remote --exit-code --tags origin")
          .contains(
              "if=steps.version.outputs.new == 'true', run=./gradlew --no-daemon -q provenTree")
          .contains("TAG=${{ steps.version.outputs.tag }}");
    }

    @Test
    void createsTheReleaseTagOnThePushedShaWithoutCancellingTheRunOnMain() {
      String release = Objects.requireNonNull(CiWorkflow.jobs().get("release")).toString();

      assertThat(release).contains("--target \"$GITHUB_SHA\"").doesNotContain("--verify-tag");
      assertThat(SourceRoots.read(Path.of("../.github/workflows/ci.yml")))
          .contains("cancel-in-progress: ${{ github.ref != 'refs/heads/main' }}");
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
    @CsvSource({"install, ./gradlew --no-daemon gateInstall"})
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

  @Nested
  class LocalTwin {
    @ParameterizedTest
    @CsvSource({
      "test, test, ./gradlew --no-daemon gateTest",
      "heavy, heavy, scripts/with-linux-desktop.sh ./gradlew --no-daemon gateHeavy",
      "stand, stand, ./gradlew --no-daemon gateStand -Pmodelfree -Pengine=compose",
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
  class ReleaseAssets {
    @Test
    void attachesTheCycloneDxSbomToTheReleaseBesideTheJar() {
      String release = Objects.requireNonNull(CiWorkflow.jobs().get("release")).toString();

      assertThat(release)
          .contains("./gradlew --no-daemon gateRelease")
          .contains("build/reports/sbom/jagt.cdx.json")
          .contains("jagt-$version.cdx.json")
          .contains("gh release upload \"$TAG\" build/release/*");
    }

    @Test
    void attachesTheInstallScriptUnderAnUnversionedNameSoTheLatestReleaseServesIt() {
      String release = Objects.requireNonNull(CiWorkflow.jobs().get("release")).toString();

      assertThat(release).contains("cp ../install.sh build/release/install.sh");
    }

    @Test
    void attachesThePowerShellInstallerBesideTheShellOne() {
      String release = Objects.requireNonNull(CiWorkflow.jobs().get("release")).toString();

      assertThat(release).contains("cp ../install.ps1 build/release/install.ps1");
    }

    @Test
    void publishesTheImageWithItsSbom() {
      assertThat(SourceRoots.read(Path.of("scripts/publish-image.sh"))).contains("--sbom=true");
    }

    @Test
    void attachesTheSbomToTheGitlabReleaseToo() {
      assertThat(CiWorkflow.gitlabText())
          .contains("./gradlew --no-daemon gateRelease")
          .contains("orchestrator-backend/build/reports/sbom/jagt.cdx.json");
      assertThat(SourceRoots.read(GATES)).contains("gateRelease: ['bootJar', 'cyclonedxBom'],");
    }

    @Test
    void attachesSha256FilesForTheJarAndTheImageToTheRelease() {
      String release = Objects.requireNonNull(CiWorkflow.jobs().get("release")).toString();

      assertThat(release)
          .contains("sha256sum \"jagt-$version.jar\" \"jagt-$version.cdx.json\"")
          .contains("jagt-$version.image.sha256");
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

  @Nested
  class ProvenanceSigning {
    @Test
    void signsProvenanceOfTheJarAndTheImageByOnePinnedAction() {
      String release = Objects.requireNonNull(CiWorkflow.jobs().get("release")).toString();

      assertThat(release)
          .contains("actions/attest-build-provenance@4d101475d8b20a2381f78447822ac1eab6504dd8")
          .contains("orchestrator-backend/build/release/*.jar")
          .contains("orchestrator-backend/build/release/*.cdx.json")
          .contains("orchestrator-backend/build/release/*.sha256")
          .contains("subject-digest=${{ steps.image.outputs.digest }}")
          .contains("push-to-registry=true");
    }

    @Test
    void grantsTheReleaseJobTheRightsToSignAndStoreAttestations() {
      String permissions =
          String.valueOf(
              Objects.requireNonNull(CiWorkflow.jobs().get("release")).get("permissions"));

      assertThat(permissions).contains("attestations=write").contains("id-token=write");
    }
  }

  @Nested
  class ImageBuildAndScan {
    @Test
    void buildsTheBaseImageForBothPlatformsAndSignsItsProvenance() {
      String workflow = SourceRoots.read(Path.of("../.github/workflows/base-image.yml"));
      String script = SourceRoots.read(Path.of("scripts/publish-base-image.sh"));

      assertThat(script).contains("--platform linux/amd64,linux/arm64").contains("--sbom=true");
      assertThat(workflow)
          .contains("actions/attest-build-provenance@4d101475d8b20a2381f78447822ac1eab6504dd8")
          .contains("subject-digest: ${{ steps.image.outputs.digest }}")
          .contains("attestations: write");
    }

    @Test
    void buildsTheStandBaseAfterTheOsBaseFromItsOwnDockerfileOnTheOsBaseTag() {
      String workflow = SourceRoots.read(Path.of("../.github/workflows/base-images.yml"));
      String script = SourceRoots.read(Path.of("scripts/publish-base-image.sh"));
      String dockerfile = SourceRoots.read(Path.of("../base/Dockerfile.stand"));

      assertThat(workflow)
          .containsSubsequence(
              "name: base\n      dockerfile: Dockerfile\n",
              "needs: base",
              "name: stand-base\n      dockerfile: Dockerfile.stand\n      from: base");
      assertThat(script).contains("BASE=ghcr.io/${GITHUB_REPOSITORY,,}-${from}:base");
      assertThat(dockerfile).contains("FROM ${BASE}").contains("@anthropic-ai/claude-code");
    }

    @Test
    void buildsTheCiImageFromItsDockerfileBesideTheOtherBaseImages() {
      assertThat(SourceRoots.read(Path.of("../.github/workflows/base-images.yml")))
          .contains("name: ci\n      dockerfile: Dockerfile.ci");
      assertThat(SourceRoots.read(Path.of("../base/Dockerfile.ci")))
          .containsPattern("(?m)^FROM eclipse-temurin:25-jdk-noble@sha256:[0-9a-f]{64}$")
          .containsPattern("(?m)^FROM node:22\\S+@sha256:[0-9a-f]{64} AS node$")
          .contains("linux-test-deps.sh");
    }

    @ParameterizedTest
    @CsvSource({"base, Dockerfile", "stand-base, Dockerfile.stand", "ci, Dockerfile.ci"})
    void scansEachBaseImageTheRegistryWorkflowPublishesInTheLocalAudit(
        String name, String dockerfile) {
      assertThat(SourceRoots.read(Path.of("../.github/workflows/base-images.yml")))
          .contains("name: " + name + "\n      dockerfile: " + dockerfile);
      assertThat(
              SourceRoots.read(
                  Path.of("build-logic/src/main/java/dev/jagt/gradle/audit/BaseImages.java")))
          .contains("new Image(\"" + name + "\", \"" + dockerfile + "\"");
      assertThat(SourceRoots.read(Path.of("scripts/ci-local.sh")))
          .contains("audit) images=1")
          .contains("./gradlew --no-daemon baseImageScan -Paudit.base=origin/main");
      assertThat(SourceRoots.read(Path.of("../.github/workflows/base-image.yml")))
          .contains("scripts/vulnerability-scan.sh scan image");
    }

    @Test
    void runsTheLocalGateInTheImageCiPinsAndBuildsItWhenItsDigestIsNotPullable() {
      assertThat(SourceRoots.read(Path.of("scripts/linux-suite.sh")))
          .contains("workflows/ci.yml")
          .contains("docker pull")
          .contains("base/Dockerfile.ci");
    }

    @Test
    void scansTheBaseImageByDigestWithTheChecksumVerifiedScanBinary() {
      String workflow = SourceRoots.read(Path.of("../.github/workflows/base-image.yml"));
      String scan = SourceRoots.read(Path.of("scripts/vulnerability-scan.sh"));

      assertThat(workflow)
          .contains(
              "scripts/vulnerability-scan.sh scan image ${{ steps.image.outputs.name }}@${{"
                  + " steps.image.outputs.digest }}")
          .doesNotContain("osv-scanner-action");
      assertThat(scan).contains("sha256sum -c").contains("\"$tool\" \"$@\"");
    }

    @Test
    void failsAnImageScanOnlyWhenFindingHasPublishedFix() {
      String scan = SourceRoots.read(Path.of("scripts/vulnerability-scan.sh"));
      String dockerfile = SourceRoots.read(Path.of("../base/Dockerfile"));

      assertThat(scan).contains("--format vertical").contains("Minimal Fix Version: '[^N]");
      assertThat(dockerfile).contains("apt-get upgrade -y");
    }

    @Test
    void passesAnImageScanWhenTheOnlyFixNeedsUbuntuPro() {
      String scan = SourceRoots.read(Path.of("scripts/vulnerability-scan.sh"));

      assertThat(scan).contains("grep -Evq '[~+]esm'");
    }

    @Test
    void keepsTheNewestTenUntaggedBaseImagesWithTheirChildrenByOnePinnedAction() {
      String workflow = SourceRoots.read(Path.of("../.github/workflows/base-image.yml"));

      assertThat(workflow)
          .containsPattern("dataaxiom/ghcr-cleanup-action@[0-9a-f]{40}")
          .contains("packages: ${{ github.event.repository.name }}-${{ inputs.name }}")
          .contains("keep-n-untagged: 10")
          .contains("delete-partial-images: true")
          .contains("delete-orphaned-images: true")
          .doesNotContain("delete-package-versions");
    }
  }

  @Nested
  class ReleasePruning {
    @Test
    void deletesTheImageOfEveryReleaseTheRetentionDeletesAndEveryPagesDeploymentButTheNewest() {
      String release = Objects.requireNonNull(CiWorkflow.jobs().get("release")).toString();

      assertThat(release)
          .containsPattern("dataaxiom/ghcr-cleanup-action@[0-9a-f]{40}")
          .contains("delete-tags=${{ steps.retention.outputs.image-tags }}")
          .contains("jq -r '.[1:][] | .id'")
          .doesNotContain("REFS")
          .contains("state=inactive")
          .contains("deployments/$id")
          .contains("packages=write")
          .contains("deployments=write");
    }

    @Test
    void deletesOneReleaseOnlyWhenOlderThanNinetyDaysAndNotTheLatestPatchOfTheLastTwoMinors() {
      String release = Objects.requireNonNull(CiWorkflow.jobs().get("release")).toString();

      assertThat(release)
          .contains("keep the latest patch of the last two minors and every release under 90 days")
          .contains("group_by(.minor) | map(max_by(.createdAt))")
          .contains(".[:2] | map(.tagName)) as $kept")
          .contains("now - 7776000")
          .contains(
              "select(.createdAt < $cutoff) | select(.tagName as $t | $kept | index($t) | not)");
      assertThat(SourceRoots.read(Path.of("../docs/server.md")))
          .contains("stays pullable 90 days at least")
          .contains("latest patch of the last two minors")
          .contains("mirror the image you pin");
    }
  }

  @Nested
  class SecurityScanning {
    @Test
    void scansLiveDataPerPushOnlyOnTheDependencyDiff() {
      Map<String, Object> audit = Objects.requireNonNull(CiWorkflow.jobs().get("audit"));

      assertThat(String.valueOf(audit.get("env")))
          .contains("format('origin/{0}', github.base_ref)")
          .contains("github.event.before");
      assertThat(String.valueOf(audit.get("steps")))
          .contains("run=./gradlew --no-daemon gateScan -Paudit.base=\"$AUDIT_BASE\"");
    }

    @Test
    void scansGitlabOnItsScheduleAndOnTheDependencyDiffThroughTheSameGate() {
      assertThat(CiWorkflow.gitlabText())
          .contains("audit:\n  stage: test")
          .contains("- if: $CI_PIPELINE_SOURCE == \"schedule\"")
          .contains("compare_to: refs/heads/main")
          .contains("- board/package-lock.json");
    }

    @ParameterizedTest
    @ValueSource(strings = {"test", "heavy", "stand", "install"})
    void readsNoLiveVulnerabilityDataInTheOtherPerPushJobs(String job) {
      assertThat(String.valueOf(Objects.requireNonNull(CiWorkflow.jobs().get(job)).get("steps")))
          .doesNotContain("npm audit")
          .doesNotContain("vulnerability-scan.sh")
          .doesNotContain("gateScan");
    }

    @Test
    void runsTheNightlyScanWithNoBaseSoItAlwaysScans() {
      assertThat(SourceRoots.read(Path.of("scripts/linux-suite.sh")))
          .contains("nightly-scan) echo './gradlew --no-daemon gateScan'");
      assertThat(SourceRoots.read(Path.of("../.github/workflows/nightly.yml")))
          .doesNotContain("audit.base");
    }

    @Test
    void scansTheTestJobForSecretsInTheTreeAndFullHistoryOnBothCiEngines() {
      String steps =
          String.valueOf(Objects.requireNonNull(CiWorkflow.jobs().get("test")).get("steps"));

      assertThat(steps).contains("fetch-depth=0").contains("run=scripts/linux-suite.sh test");
      assertThat(SourceRoots.read(GATES))
          .contains("gateTest: ['secretScan', 'boardCheck',")
          .contains("'orchestrator-backend/scripts/secret-scan.sh'");
      assertThat(CiWorkflow.gitlabText()).contains("GIT_DEPTH: \"0\"").contains("gateTest");
    }

    @Test
    void scansTheReleaseSbomForKnownVulnerabilitiesInGitlabsAuditJobThroughTheSharedGate() {
      Map<?, ?> pipeline = new Yaml().load(CiWorkflow.gitlabText());
      Map<?, ?> audit = (Map<?, ?>) Objects.requireNonNull(pipeline.get("audit"));

      assertThat(String.valueOf(audit.get("script"))).contains("gateScan");
    }

    @Test
    void scansTheReleaseSbomOnEveryEngineThroughTheSharedScriptNotTheAction() {
      assertThat(SourceRoots.read(GATES))
          .contains("gateScan: ['boardAudit', 'vulnerabilityScan'],")
          .contains("file('scripts/vulnerability-scan.sh')");
      assertThat(SourceRoots.read(Path.of("../.github/workflows/ci.yml")))
          .doesNotContain("osv-scanner-action");
      assertThat(SourceRoots.read(Path.of("scripts/linux-suite.sh")))
          .contains("nightly-scan) echo './gradlew --no-daemon gateScan'");
      assertThat(SourceRoots.read(Path.of("../.github/workflows/nightly.yml")))
          .doesNotContain("osv-scanner-action");
      assertThat(CiWorkflow.gitlabText()).doesNotContain("osv-scanner-action");
    }

    @Test
    void verifiesTheSecretScannerBinaryByChecksumAndScansTreeAndHistory() {
      assertThat(SourceRoots.read(Path.of("scripts/secret-scan.sh")))
          .containsPattern("sha256=[0-9a-f]{64}")
          .contains("sha256sum -c")
          .contains("gitleaks\" dir")
          .contains("gitleaks\" git");
    }
  }

  @Nested
  class CodeqlAnalysis {
    @Test
    void analysesJavaAndJavaScriptWithCodeqlOnPushAndPullRequestToMain() {
      Map<?, ?> workflow = new Yaml().load(SourceRoots.read(CODEQL));
      Map<?, ?> on = (Map<?, ?>) Objects.requireNonNull(workflow.get(true));
      Set<String> triggers = on.keySet().stream().map(String::valueOf).collect(Collectors.toSet());

      assertThat(triggers).containsExactlyInAnyOrder("push", "pull_request");
      assertThat(SourceRoots.read(CODEQL))
          .contains("language: java-kotlin")
          .contains("language: javascript-typescript");
    }

    @Test
    void letsCodeqlReadTheRepositoryAndWriteSecurityEventsOnItsAnalyseJobOnly() {
      Map<?, ?> workflow = new Yaml().load(SourceRoots.read(CODEQL));
      Map<?, ?> analyse =
          (Map<?, ?>)
              Objects.requireNonNull(
                  ((Map<?, ?>) Objects.requireNonNull(workflow.get("jobs"))).get("analyse"));

      assertThat(workflow.get("permissions")).isEqualTo(Map.of("contents", "read"));
      assertThat(analyse.get("permissions"))
          .isEqualTo(Map.of("contents", "read", "security-events", "write"));
    }

    @Test
    void failsTheCodeqlRunOnFindingsOfSeverityErrorAndPinsEveryActionBySha() {
      String workflow = SourceRoots.read(CODEQL);

      assertThat(workflow)
          .contains("orchestrator-backend/scripts/codeql-errors.sh sarif-results/*.sarif")
          .doesNotContainPattern("uses: [^.\\n]+@(?![0-9a-f]{40} )");
      assertThat(SourceRoots.read(Path.of("scripts/codeql-errors.sh")))
          .contains("== \"error\"")
          .contains("[ \"$count\" -eq 0 ]");
    }

    @Test
    void runsCodeqlLocallyWithTheBundleOfTheActionTheWorkflowPinsAndVerifiesItByChecksum() {
      String script = SourceRoots.read(Path.of("scripts/codeql-local.sh"));

      assertThat(SourceRoots.read(CODEQL))
          .contains("github/codeql-action/init@f3bbb05694c2f74569081c28664c0866d64dec21 # v4.39.3");
      assertThat(script)
          .contains("action=v4.39.3 ")
          .containsPattern("sha256=[0-9a-f]{64}")
          .contains("sha256sum -c")
          .contains("--codescanning-config=\"$config\"")
          .contains(
              "-p $src/orchestrator-backend --no-daemon --no-build-cache --rerun-tasks gateCodeq"
                  + "l\"")
          .contains("--language=javascript-typescript --build-mode=none")
          .contains("codeql-errors.sh");
      assertThat(SourceRoots.read(Path.of("scripts/linux-suite.sh")))
          .contains("codeql) echo 'scripts/codeql-local.sh' ;;");
    }

    @Test
    void scansCodeqlLocallyOverTheCommittedHeadNeverTheWorkingTreesIgnoredFiles() {
      String script = SourceRoots.read(Path.of("scripts/codeql-local.sh"));

      assertThat(script)
          .contains("git clone --quiet --shared --no-checkout \"$root\" \"$src\"")
          .doesNotContain("--source-root=\"$root\"");
    }
  }

  @Nested
  class ImageDigestHandoff {
    @Test
    void pinsTheCiImageByDigestInTheWorkflowEnvironment() {
      assertThat(SourceRoots.read(Path.of("../.github/workflows/ci.yml")))
          .containsPattern("\\n  JAGT_CI_IMAGE: ghcr\\.io/\\S+-ci:base@sha256:[0-9a-f]{64}\n");
    }

    @Test
    void handsTheImageDigestToTheWorkflowFromThePublishScript() {
      assertThat(SourceRoots.read(Path.of("scripts/publish-image.sh")))
          .contains("--metadata-file")
          .contains("digest=");
    }
  }
}
