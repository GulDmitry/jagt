package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.worktree.WorktreeContainers;
import dev.jagt.orchestrator.service.git.WorktreeCommand;
import dev.jagt.orchestrator.service.worktree.briefing.SubAgentBriefing;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.task.repo.NewRepo;
import java.nio.file.Path;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** What a worktree is given once cut: the briefing of its session, and the project's own setup. */
@Component
@RequiredArgsConstructor
@Slf4j
public class FreshWorktree {

  private final SubAgentBriefing briefing;
  private final WorktreeCommand commands;
  private final WorktreeContainers containers;
  private final ProjectInstall install;

  public void nameStack(Path worktree) {
    containers.writeStackName(worktree);
  }

  public SubAgentBriefing briefing() {
    return briefing;
  }

  /**
   * The project's install cloned in, then its {@code setupCommand} in the worktree; a failure or
   * the limit throws.
   */
  public void setUp(NewTask request, NewRepo repo) {
    install.intoWorktree(repo);
    List<String> template = repo.config().setupCommand();
    if (template.isEmpty()) {
      return;
    }
    WorktreeCommand.Outcome outcome =
        commands.run(
            repo.worktreePath(), repo.config().setupTimeoutOrDefault(), template, request.taskId());
    String said = outcome.failure();
    if (said != null) {
      log.atWarn()
          .setMessage("worktree setup failed")
          .addKeyValue("project", repo.project())
          .addKeyValue("cmd", String.join(" ", outcome.command()))
          .addKeyValue("cause", OneLine.clipped(said))
          .log();
      throw new SetupFailed("[" + repo.project() + "] setupCommand " + said);
    }
  }
}
