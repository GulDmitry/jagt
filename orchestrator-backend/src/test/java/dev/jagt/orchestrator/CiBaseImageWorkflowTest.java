package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CiBaseImageWorkflowTest {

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
