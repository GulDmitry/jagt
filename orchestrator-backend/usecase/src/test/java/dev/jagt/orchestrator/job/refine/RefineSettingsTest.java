package dev.jagt.orchestrator.job.refine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.job.refine.RefineSettings.Settings;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.RoleConfig;
import dev.jagt.orchestrator.service.ConfigService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RefineSettingsTest {

  @TempDir private Path root;

  private final ConfigService configService = mock(ConfigService.class);
  private final OrchestratorPaths paths = mock(OrchestratorPaths.class);

  @Test
  void roleIsOffWithoutJagtYml() {
    when(paths.root()).thenReturn(root);
    when(configService.load()).thenReturn(ConfigFile.defaults());

    assertThat(new RefineSettings(configService, paths).load().enabled()).isFalse();
  }

  @Test
  void roleIsOnWhereJagtYmlTurnsItOn() {
    when(paths.root()).thenReturn(root);
    when(configService.load())
        .thenReturn(ConfigFile.defaults().withRoles(Map.of("refine", new RoleConfig(true, null))));

    assertThat(new RefineSettings(configService, paths).load().enabled()).isTrue();
  }

  @Test
  void thresholdIsThreeRequestsInThirtyDaysWithoutFile() {
    when(paths.root()).thenReturn(root);
    when(configService.load()).thenReturn(ConfigFile.defaults());

    Settings read = new RefineSettings(configService, paths).load();

    assertThat(read.intervalHours()).isEqualTo(24);
    assertThat(read.threshold().requests()).isEqualTo(3);
    assertThat(read.threshold().days()).isEqualTo(30);
    assertThat(read.unmatchedDays()).isEqualTo(180);
  }

  @Test
  void refineFileOverridesWhatItNamesAndKeepsTheRest() throws IOException {
    Files.createDirectories(root.resolve("roles/refine"));
    Files.writeString(
        root.resolve("roles/refine/refine.yml"),
        """
        project: api
        threshold:
          requests: 5
        homes:
          rule: ["docs/rules/"]
        """);
    when(paths.root()).thenReturn(root);
    when(configService.load()).thenReturn(ConfigFile.defaults());

    Settings read = new RefineSettings(configService, paths).load();

    assertThat(read.project()).isEqualTo("api");
    assertThat(read.threshold().requests()).isEqualTo(5);
    assertThat(read.threshold().days()).isEqualTo(30);
    assertThat(read.homes()).isEqualTo(Map.of("rule", List.of("docs/rules/")));
  }

  @Test
  void fileNamingNoHomesKeepsTheHomesTheDistNamed() throws IOException {
    Files.createDirectories(root.resolve("roles/refine"));
    Files.writeString(
        root.resolve("roles/refine/refine.yml.dist"), "homes:\n  rule: [\"docs/rules/\"]\n");
    Files.writeString(root.resolve("roles/refine/refine.yml"), "project: api\n");
    when(paths.root()).thenReturn(root);
    when(configService.load()).thenReturn(ConfigFile.defaults());

    Settings read = new RefineSettings(configService, paths).load();

    assertThat(read.homes()).isEqualTo(Map.of("rule", List.of("docs/rules/")));
  }

  @Test
  @Tag("scenario:refine/a-value-that-is-not-a-positive-number")
  void valueThatIsNotPositiveNumberLeavesTheDefault() throws IOException {
    Files.createDirectories(root.resolve("roles/refine"));
    Files.writeString(
        root.resolve("roles/refine/refine.yml"), "threshold:\n  requests: 0\n  days: many\n");
    when(paths.root()).thenReturn(root);
    when(configService.load()).thenReturn(ConfigFile.defaults());

    Settings read = new RefineSettings(configService, paths).load();

    assertThat(read.threshold().requests()).isEqualTo(3);
    assertThat(read.threshold().days()).isEqualTo(30);
  }

  @Test
  @Tag("scenario:refine/a-file-of-settings-cannot-be-parsed")
  void fileThatIsNotYamlLeavesTheDefaults() throws IOException {
    Files.createDirectories(root.resolve("roles/refine"));
    Files.writeString(root.resolve("roles/refine/refine.yml"), "threshold: [unclosed");
    when(paths.root()).thenReturn(root);
    when(configService.load()).thenReturn(ConfigFile.defaults());

    assertThat(new RefineSettings(configService, paths).load().threshold().requests()).isEqualTo(3);
  }

  @Test
  @Tag("scenario:refine-change/the-replay-command-is-read")
  void replayCommandAndItsTimeoutComeFromTheFile() throws IOException {
    Files.createDirectories(root.resolve("roles/refine"));
    Files.writeString(
        root.resolve("roles/refine/refine.yml"),
        """
        replay:
          command: ["./gradlew", "-q", "test", "--tests", "{test}"]
          timeoutMinutes: 12
        """);
    when(paths.root()).thenReturn(root);
    when(configService.load()).thenReturn(ConfigFile.defaults());

    Settings read = new RefineSettings(configService, paths).load();

    assertThat(read.replay().command())
        .containsExactly("./gradlew", "-q", "test", "--tests", "{test}");
    assertThat(read.replay().timeoutMinutes()).isEqualTo(12);
  }
}
