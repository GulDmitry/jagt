package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class CiReleaseWorkflowTest {

  private static final Path GATES = Path.of("build-logic/src/main/groovy/jagt.suites.gradle");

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
