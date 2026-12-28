package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.port.codehost.PushedTips;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.ProjectName;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ResolvingTest {

  private final TaskState twoRequests =
      TaskStateBuilder.of(null, null, TaskStatus.CI_POLLING)
          .repos(
              List.of(
                  new TaskRepo("api", "/wt", "git@host:g/api.git", "http://mr/api"),
                  new TaskRepo("web", "/web-wt", "git@host:g/web.git", "http://mr/web")))
          .build();

  @ParameterizedTest
  @CsvSource({"true, true", "false, false"})
  void aGitReadOfTheLastOpenRequestCompletesTheMergeOnlyWhereItFoundItMerged(
      boolean merged, boolean completes) {
    TaskState webMerged = twoRequests.withRepos(r -> r.withMerged("web", true));
    Generation readAt = Resolving.round(webMerged);

    TaskMove resolved =
        Resolving.resolved(
            webMerged, new HostMove.MergedByGit(readAt, new ProjectName("api"), merged, false));

    assertThat(resolved)
        .isEqualTo(new HostMove.MergedByGit(readAt, new ProjectName("api"), merged, completes));
  }

  @Test
  void aHostReadOfTheLastOpenRequestCompletesTheMerge() {
    TaskState webMerged = twoRequests.withRepos(r -> r.withMergedByHost("web"));
    Generation readAt = Resolving.round(webMerged);

    TaskMove resolved =
        Resolving.resolved(
            webMerged, new HostMove.MergedByHost(readAt, new ProjectName("api"), false));

    assertThat(resolved).isEqualTo(new HostMove.MergedByHost(readAt, new ProjectName("api"), true));
  }

  @Test
  void aHostReadWhileAnotherRequestIsOpenDoesNotCompleteTheMerge() {
    Generation readAt = Resolving.round(twoRequests);

    TaskMove resolved =
        Resolving.resolved(
            twoRequests, new HostMove.MergedByHost(readAt, new ProjectName("api"), false));

    assertThat(resolved)
        .isEqualTo(new HostMove.MergedByHost(readAt, new ProjectName("api"), false));
  }

  @ParameterizedTest
  @CsvSource({"aaa, true", "bbb, false"})
  void aChecksReadIsOnTheHeadOnlyWhereItsTipIsTheHeadTheTaskHas(String tip, boolean onHead) {
    TaskState task = twoRequests.withChecks(c -> c.withHead("aaa"));
    Generation readAt = Resolving.round(task);

    TaskMove resolved =
        Resolving.resolved(
            task,
            new HostMove.ChecksRead(readAt, Pipeline.GREEN, new PushedTips(tip), false, List.of()));

    assertThat(resolved)
        .isEqualTo(
            new HostMove.ChecksRead(
                readAt, Pipeline.GREEN, new PushedTips(tip), onHead, List.of()));
  }
}
