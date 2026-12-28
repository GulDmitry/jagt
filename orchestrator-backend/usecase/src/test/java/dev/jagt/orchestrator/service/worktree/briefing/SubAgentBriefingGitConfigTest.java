package dev.jagt.orchestrator.service.worktree.briefing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import dev.jagt.orchestrator.config.session.AutoplanConfig;
import dev.jagt.orchestrator.config.session.DiagnoseConfig;
import dev.jagt.orchestrator.config.session.VisualizeConfig;
import dev.jagt.orchestrator.service.log.BoardUrl;
import dev.jagt.orchestrator.service.scenario.TicketScenarios;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.task.repo.NewRepo;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SubAgentBriefingGitConfigTest {

  @TempDir private Path root;

  @Test
  @Tag("scenario:git-trust/a-commit-with-no-identity")
  void keepsTheGitConfigRuleWhereTheHumansCopyDropsIt() throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(
        root.resolve("roles/session/brief.md"), "## context\n\n<rules>\n1. Work.\n</rules>\n");
    FakeHost host = FakeHost.machine();
    SubAgentBriefing agent =
        new SubAgentBriefing(
            new SessionBrief(
                new OrchestratorPaths(
                    OrchestratorProperties.defaults().withRoot(root.toString()), host)),
            mock(TicketScenarios.class, _ -> ""),
            new OrchestratorPaths(
                OrchestratorProperties.defaults().withRoot(root.toString()), host),
            new BoardUrl("8290", ""));
    NewRepo web =
        new NewRepo(
            "web",
            new ProjectConfig("/repo/web", "origin/main", "dev", List.of()),
            Path.of("/repo/web"),
            Path.of("/w/ABC-42"),
            Path.of("/repo/web/.git"),
            "origin/main",
            "git@host:g/web.git",
            true);

    String briefing =
        agent.of(
            NewTask.builder("ABC-42", "web").build(),
            web,
            List.of(web),
            AutoplanConfig.defaults(),
            VisualizeConfig.defaults(),
            DiagnoseConfig.defaults(),
            Map.of());

    assertThat(briefing)
        .contains(
            "1. Work.",
            "No `git config` write: its file is shared by every worktree.",
            "The host holds the commit identity;",
            "a commit finding none is a question (rule 1).");
  }
}
