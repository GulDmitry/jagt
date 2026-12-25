package dev.jagt.orchestrator.startup.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ConfigCheckUnknownKeysTest {

  @TempDir private Path root;
  private ConfigCheckWorldModel world;

  @BeforeEach
  void checkOverTheTempRoot() {
    world = new ConfigCheckWorldModel(root);
  }

  @Tag("scenario:config-keys/a-misspelt-key")
  @Tag("scenario:config-keys/a-key-below-a-bound-record")
  @Tag("scenario:config-keys/a-key-inside-a-list")
  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      textBlock =
          """
          codeHostName: gitlab                  | orchestrator.codeHostName             | orchestrator.codeHost
          viewer: { sesion: jagt }              | orchestrator.viewer.sesion            | orchestrator.viewer.session
          projects: { demo: { basebranch: x } } | orchestrator.projects.demo.basebranch | orchestrator.projects.demo.baseBranch
          infraWait: { backof: [5m] }           | orchestrator.infraWait.backof         | orchestrator.infraWait.backoff
          agent: { tiers: [ { modle: opus } ] } | orchestrator.agent.tiers[0].modle     | orchestrator.agent.tiers[0].model
          """)
  void refusesEveryKeyNoRecordReadsNamingItsPathFileAndNearestKey(
      String written, String path, String nearest) throws Exception {
    Files.writeString(root.resolve("jagt.yml"), "orchestrator:\n  " + written + "\n");

    assertThat(world.check().problems())
        .anySatisfy(problem -> {
          assertThat(problem.key()).isEqualTo(path);
          assertThat(problem.text())
              .contains("Did you mean " + nearest + "?", root.resolve("jagt.yml").toString());
        });
  }

  @Tag("scenario:config-keys/a-key-near-no-known-key")
  @Test
  void refusesKeyNearNoKnownKeyWithoutSuggestion() throws Exception {
    Files.writeString(root.resolve("jagt.yml"), "orchestrator:\n  zzzzzzzz: 1\n");

    assertThat(world.check().problems())
        .singleElement()
        .satisfies(problem -> {
          assertThat(problem.key()).isEqualTo("orchestrator.zzzzzzzz");
          assertThat(problem.text()).doesNotContain("Did you mean");
        });
  }

  @Tag("scenario:config-keys/a-key-below-a-role")
  @Test
  void refusesRoleKeyOfTheMasterButTakesAnyRoleIdWithItsOwnKeys() throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        """
        orchestrator:
          roles:
            master: { mdoe: act }
            audit: { model: opus }
        """);

    assertThat(world.check().problems())
        .singleElement()
        .satisfies(problem -> {
          assertThat(problem.key()).isEqualTo("orchestrator.roles.master.mdoe");
          assertThat(problem.text()).contains("orchestrator.roles.master.mode");
        });
  }

  @Tag("scenario:config-keys/a-key-an-environment-reader-names")
  @Test
  void takesTopLevelKeyHeldByRecordAndWrittenNull() throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"), "orchestrator:\n  livePort: 8290\n  codeHostName:\n");

    assertThat(world.check().problems()).isEmpty();
  }
}
