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
    FakePathsWorld paths,
    FakeAgentWorld agent,
    FakeAwaitsWorld awaits,
    FakeReviewerWorld reviewer) {

  static FlowHarness forTask(ApplicationContext context, Path workspace, String task, int port) {
    FakePathsWorld paths = new FakePathsWorld(context, workspace, task);
    FakeAgentWorld agent = new FakeAgentWorld(context, paths, task, port);
    FakeAwaitsWorld awaits = new FakeAwaitsWorld(context, paths, task);
    return new FlowHarness(
        context, task, paths, agent, awaits, new FakeReviewerWorld(context, paths, agent, awaits));
  }

  void leaveNothingBehind() {
    context.getBean(StateService.class).removeTask(task);
    await()
        .atMost(FakeAwaitsWorld.deployCeiling())
        .pollInterval(Duration.ofMillis(100))
        .until(() ->
            context
                .getBean(JobScheduler.class)
                .statuses(context.getBean(Clock.class).millis())
                .stream()
                .noneMatch(JobScheduler.Status::running));
    FakeRepositoryWorld.forgetTask(paths.repo(), paths.worktree(), task);
    FakeRepositoryWorld.resetDeployBranch(paths.repo());
    FakeTmuxWorld.killTmuxSessions(
        Objects.requireNonNull(context.getBean(TmuxProperties.class).command()));
  }
}
