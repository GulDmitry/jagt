package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.yaml.snakeyaml.Yaml;

class CiSecurityScanWorkflowTest {

  private static final Path CODEQL = Path.of("../.github/workflows/codeql.yml");

  private static final Path GATES = Path.of("build-logic/src/main/groovy/jagt.suites.gradle");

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
}
