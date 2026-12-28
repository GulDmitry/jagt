package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ServerStarterTest {

  private static final Path SERVER = Path.of("../jagt.server.yml.dist");
  private static final Path REFERENCE = Path.of("../docs/configuration");

  @Test
  void everyKeyOfTheServerStarterIsDescribedInTheConfigurationPagesAlone() {
    String server = SourceRoots.read(SERVER);
    String desktop = DocFiles.markdownJoinedIn(REFERENCE);

    assertThat(
            Pattern.compile("(?m)^\\s*([a-zA-Z]+):")
                .matcher(server)
                .results()
                .map(match -> match.group(1))
                .distinct()
                .filter(
                    key -> !Pattern.compile("(?m)^\\s*#?\\s*" + key + ":").matcher(desktop).find()))
        .isEmpty();
  }

  @Test
  void theServerStarterDescribesNoKeyInProse() {
    String server = SourceRoots.read(SERVER);

    assertThat(Pattern.compile("(?m)^\\s*#.{100,}$").matcher(server).find()).isFalse();
  }

  @Test
  void theServerStarterEndsSessionsOnStopAndLogsToTheConsole() {
    String server = SourceRoots.read(SERVER);

    assertThat(server).containsPattern("(?m)^  onStop: end\\b");
    assertThat(server).containsPattern("(?m)^  logging: console\\b");
  }

  @Test
  @Tag("scenario:server-environment/the-server-starter-runs-its-sessions-in-herdr")
  void theServerStarterChoosesHerdrAndTheImageInstallsItsPinnedReleaseByDigest() {
    String server = SourceRoots.read(SERVER);
    String image = SourceRoots.read(Path.of("../base/Dockerfile"));

    assertThat(server).containsPattern("(?m)^  multiplexer: herdr\\b");
    assertThat(image)
        .contains(
            "HERDR_VERSION=v0.9.5",
            "14d9e8bc8b4a9e0118d77c32266f76d461f09b40342eb23752960bd89f59929d",
            "17d7536f2da50859523680ef279dffcac8e4a235f4e46fe8da6c2ec44141897c",
            "sha256sum -c");
  }

  @Test
  void theServerStarterTakesNoIdentityFromLiterals() {
    String server = SourceRoots.read(SERVER);

    assertThat(server).containsPattern("(?m)^\\s+mcpConfig: \\$\\{");
    assertThat(server).containsPattern("(?m)^\\s+assignee: \\$\\{");
    assertThat(server).containsPattern("(?m)webhookEnv: [A-Z][A-Z0-9_]*\\s*}");
    assertThat(server)
        .doesNotContainPattern("(?m)^\\s+(mcpConfig|assignee|passwordHash): [^$\\s#]");
  }

  @Test
  void theServerStarterSitsBehindTransportSecurityIngressWithSecureCookieAndSessionTimeout() {
    String server = SourceRoots.read(SERVER);

    assertThat(server).containsPattern("(?m)^  forward-headers-strategy: native\\b");
    assertThat(server).containsPattern("(?m)^  servlet\\.session\\.cookie\\.secure: true\\b");
    assertThat(server).containsPattern("(?m)^  servlet\\.session\\.timeout: 30m\\b");
  }

  @Test
  void theServerStarterDeploysAnApprovedRequestAndLetsTheMasterActWhereTheDesktopDoesNot() {
    String server = SourceRoots.read(SERVER);
    String desktop = DocFiles.markdownJoinedIn(REFERENCE);

    assertThat(server).containsPattern("(?m)^  deploy:\\n    onApproval: true\\b");
    assertThat(server).containsPattern("(?m)^    master:\\n      mode: act\\b");
    assertThat(server).containsPattern("(?m)^  autoReview:\\n    enabled: true\\b");
    assertThat(server).containsPattern("(?m)^    waitingMaxIntervalMinutes: 60\\b");
    assertThat(desktop).containsPattern("(?m)^  # deploy:\\n  #   onApproval: false\\b");
    assertThat(desktop).containsPattern("(?m)^    waitingMaxIntervalMinutes: 60\\b");
  }

  @Test
  void theServerStarterTurnsTheAcceptanceRoleOn() {
    String server = SourceRoots.read(SERVER);

    assertThat(server).containsPattern("(?m)^    acceptance:\\n      enabled: true\\b");
  }

  @Test
  @Tag("scenario:startup/a-wait-mine-does-not-name")
  void startersLeaveNoHumanWaitMineDoesNotName() {
    String server = SourceRoots.read(SERVER);
    String desktop = SourceRoots.read(Path.of("../jagt.desktop.yml.dist"));

    assertThat(server).doesNotContain("repliesToPeopleUnasked");
    assertThat(server).containsPattern("(?m)^    requireApproval: false\\b");
    assertThat(server).containsPattern("(?m)^      mine: \\[merge\\]");
    assertThat(server).containsPattern("(?m)^  tracker:\\n    mode: \"off\"");
    assertThat(desktop)
        .containsPattern(
            "(?m)^      mine: \\[scope, plan, replan, deploy, revert, reply, merge\\]");
    assertThat(desktop).containsPattern("(?m)^    wakeOnReset: true\\b");
  }
}
