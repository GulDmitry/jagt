package dev.jagt.orchestrator.config.role.brief;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RoleBriefsTest {

  @Test
  @Tag("scenario:refine/a-finished-task-names-its-briefs")
  void digestsTheBriefInForceOfEachRoleAndTakesTheHumansCopyOverTheShippedOne(@TempDir Path root)
      throws Exception {
    Files.createDirectories(root.resolve("roles/master"));
    Files.createDirectories(root.resolve("roles/session"));
    Files.createDirectories(root.resolve("roles/empty"));
    Files.writeString(root.resolve("roles/master/brief.md.dist"), "shipped");
    Files.writeString(root.resolve("roles/master/brief.md"), "mine");
    Files.writeString(root.resolve("roles/session/brief.md.dist"), "shipped");
    RoleBriefs briefs =
        new RoleBriefs(
            new OrchestratorPaths(
                OrchestratorProperties.defaults().withRoot(root.toString()), FakeHost.machine()));

    assertThat(briefs.digests())
        .containsOnlyKeys("master", "session")
        .containsEntry("session", "698310fadbfa")
        .doesNotContainEntry("master", "698310fadbfa");
  }

  @Test
  @Tag("scenario:judgement-resilience/an-edited-brief-is-flagged")
  void namesEachBriefFileThatDiffersFromItsShippedCopyAndNoOther(@TempDir Path root)
      throws Exception {
    Files.createDirectories(root.resolve("roles/master"));
    Files.createDirectories(root.resolve("roles/session"));
    Files.createDirectories(root.resolve("roles/triage"));
    Files.createDirectories(root.resolve("roles/mine"));
    Files.writeString(root.resolve("roles/master/brief.md.dist"), "shipped");
    Files.writeString(root.resolve("roles/master/brief.md"), "edited");
    Files.writeString(root.resolve("roles/session/brief.md.dist"), "shipped");
    Files.writeString(root.resolve("roles/session/brief.md"), "shipped");
    Files.writeString(root.resolve("roles/triage/brief.md.dist"), "shipped");
    Files.writeString(root.resolve("roles/mine/brief.md"), "a role with no shipped brief");
    RoleBriefs briefs =
        new RoleBriefs(
            new OrchestratorPaths(
                OrchestratorProperties.defaults().withRoot(root.toString()), FakeHost.machine()));

    assertThat(briefs.edited()).containsExactly("roles/master/brief.md");
  }
}
