package dev.jagt.orchestrator.config;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.host.SystemHost;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AgentBootstrapPromptTest {

  @Test
  void theShippedBootstrapPromptLeavesCommittingToTheBriefsOwnRule(@TempDir Path root)
      throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.copy(
        Path.of("../roles/session/brief.md.dist"), root.resolve("roles/session/brief.md.dist"));

    String bootstrap =
        new SessionBrief(
                new OrchestratorPaths(
                    OrchestratorProperties.defaults().withRoot(root.toString()), new SystemHost()))
            .line(Step.START);

    assertThat(bootstrap).isNotBlank().doesNotContainIgnoringCase("commit");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "CI_POLLING with the request link when told or while its pipeline runs, never outcome=wait",
        "follows the repository's style book or design system, else the nearest element",
        "A new pattern is a question (rule 1).",
        "mark and colour, rule 13, less text"
      })
  void theShippedContextHoldsItsStandingRule(String rule, @TempDir Path root) throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.copy(
        Path.of("../roles/session/brief.md.dist"), root.resolve("roles/session/brief.md.dist"));

    SessionBrief brief =
        new SessionBrief(
            new OrchestratorPaths(
                OrchestratorProperties.defaults().withRoot(root.toString()), new SystemHost()));
    String context = brief.line(Step.CONTEXT) + brief.line(Step.SELF_REVIEW);

    assertThat(context).contains(rule);
  }
}
