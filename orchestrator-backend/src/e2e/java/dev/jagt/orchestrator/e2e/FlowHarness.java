package dev.jagt.orchestrator.e2e;

import static org.awaitility.Awaitility.await;

import dev.jagt.orchestrator.adapter.tmux.TmuxProperties;
import dev.jagt.orchestrator.job.scheduler.JobScheduler;
import dev.jagt.orchestrator.service.StateService;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.Objects;
import org.springframework.context.ApplicationContext;

record FlowHarness(
    ApplicationContext context,
    String task,
    PathsWorldModel paths,
    AgentWorldModel agent,
    AwaitsWorldModel awaits,
    ReviewerWorldModel reviewer) {

  static FlowHarness forTask(ApplicationContext context, Path workspace, String task, int port) {
    PathsWorldModel paths = new PathsWorldModel(context, workspace, task);
    AgentWorldModel agent = new AgentWorldModel(context, paths, task, port);
    AwaitsWorldModel awaits = new AwaitsWorldModel(context, paths, task);
    return new FlowHarness(
        context, task, paths, agent, awaits, new ReviewerWorldModel(context, paths, agent, awaits));
  }

  void leaveNothingBehind() {
    context.getBean(StateService.class).removeTask(task);
    await()
        .atMost(AwaitsWorldModel.deployCeiling())
        .pollInterval(Duration.ofMillis(100))
        .until(() ->
            context
                .getBean(JobScheduler.class)
                .statuses(context.getBean(Clock.class).millis())
                .stream()
                .noneMatch(JobScheduler.Status::running));
    RepositoryWorldModel.forgetTask(paths.repo(), paths.worktree(), task);
    RepositoryWorldModel.resetDeployBranch(paths.repo());
    TmuxWorldModel.killTmuxSessions(
        Objects.requireNonNull(context.getBean(TmuxProperties.class).command()));
  }
}
