package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestSandboxConfigBuilder.sandboxConfig;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.agent.Sandbox;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class WorktreeSandboxNetworkTest {

  @Test
  @Tag("scenario:guards/unset")
  void reachesEveryHostAndMayRunOutsideTheSandboxUnlessConfiguredOtherwise() {
    Sandbox sandbox =
        WorktreeSandbox.of(
            sandboxConfig().build(), List.of(), Path.of("/h/me"), Path.of("/tmp"), List.of());

    assertThat(sandbox.allowedDomains()).containsExactly("*");
    assertThat(sandbox.outsideAllowed()).isTrue();
    assertThat(sandbox.weakNetwork()).isTrue();
  }

  @Test
  @Tag("scenario:guards/one-domain-allowed")
  @Tag("scenario:guards/locked-down")
  void reachesOnlyTheConfiguredDomainsWithBothWeakerSwitchesOff() {
    Sandbox sandbox =
        WorktreeSandbox.of(
            sandboxConfig()
                .withAllowedDomains(List.of(" repo.maven.apache.org ", ""))
                .withOutsideAllowed(false)
                .withWeakNetwork(false)
                .build(),
            List.of(),
            Path.of("/h/me"),
            Path.of("/tmp"),
            List.of());

    assertThat(sandbox.allowedDomains()).containsExactly("repo.maven.apache.org");
    assertThat(sandbox.outsideAllowed()).isFalse();
    assertThat(sandbox.weakNetwork()).isFalse();
  }

  @Test
  void reachesNoHostWhereTheConfiguredDomainsAreEmpty() {
    Sandbox sandbox =
        WorktreeSandbox.of(
            sandboxConfig().withAllowedDomains(List.of()).build(),
            List.of(),
            Path.of("/h/me"),
            Path.of("/tmp"),
            List.of());

    assertThat(sandbox.allowedDomains()).isEmpty();
  }
}
