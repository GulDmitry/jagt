package dev.jagt.orchestrator.service.delivery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.git.BranchPosition;
import dev.jagt.orchestrator.service.git.RepositoryReads;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class BranchRequestsTest {

  private static final String REMOTE = "git@gitlab.example.invalid:acme/shop.git";
  private static final String REQUEST =
      "https://gitlab.example.invalid/acme/shop/-/merge_requests/3823";

  private final CodeHost host = mock(CodeHost.class);
  private final ConfigService config = mock(ConfigService.class);
  private final RepositoryReads reads = mock(RepositoryReads.class);
  private final BranchPosition position = mock(BranchPosition.class);

  @Test
  @Tag("scenario:git/a-request-opened-with-an-mcp-tool")
  void readsTheRequestOpenOnTheHostFromTheTasksBranchByName() {
    when(config.load()).thenReturn(ConfigFile.defaults());
    when(config.project("shop"))
        .thenReturn(new ProjectConfig("/repo", "origin/main", null, List.of()));
    when(reads.remoteUrl(Path.of("/repo"))).thenReturn(REMOTE);
    when(host.openRequestOf("shop", REMOTE, "ABC-42")).thenReturn(new Reading.Read<>(REQUEST));
    TaskState task = TaskStateBuilder.of("shop", "/wt", TaskStatus.REVIEW_PENDING).build();

    Map<String, Reading<String>> read =
        new BranchRequests(host, config, reads, position).unrecorded(task, "ABC-42", _ -> false);

    assertThat(read).containsExactly(Map.entry("shop", new Reading.Read<>(REQUEST)));
  }

  @Test
  void asksTheHostNothingForRepositoryWhoseRequestIsRecorded() {
    when(config.load()).thenReturn(ConfigFile.defaults());
    TaskState task =
        TaskStateBuilder.of("shop", "/wt", TaskStatus.REVIEW_PENDING)
            .repos(List.of(TaskRepo.of("shop", "/wt").withMrUrl(REQUEST)))
            .build();

    Map<String, Reading<String>> read =
        new BranchRequests(host, config, reads, position).unrecorded(task, "ABC-42", _ -> false);

    assertThat(read).isEmpty();
    verifyNoInteractions(host);
  }

  @Test
  void asksTheHostNothingForProjectTheCallerPassesOver() {
    when(config.load()).thenReturn(ConfigFile.defaults());
    TaskState task = TaskStateBuilder.of("shop", "/wt", TaskStatus.REVIEW_PENDING).build();

    Map<String, Reading<String>> read =
        new BranchRequests(host, config, reads, position).unrecorded(task, "ABC-42", _ -> true);

    assertThat(read).isEmpty();
    verifyNoInteractions(host);
  }

  @Test
  void asksNoHostForProjectWithoutCodeHost() {
    ConfigFile hostless = mock(ConfigFile.class);
    when(hostless.hasNoCodeHost("shop")).thenReturn(true);
    when(config.load()).thenReturn(hostless);
    TaskState task = TaskStateBuilder.of("shop", "/wt", TaskStatus.REVIEW_PENDING).build();

    Map<String, Reading<String>> read =
        new BranchRequests(host, config, reads, position).unrecorded(task, "ABC-42", _ -> false);

    assertThat(read).isEmpty();
    verifyNoInteractions(host);
  }

  @Test
  void branchIsPushedWhereTheRemoteHoldsItsTip() {
    when(config.project("shop"))
        .thenReturn(new ProjectConfig("/repo", "origin/main", null, List.of()));
    when(position.pushedTip(Path.of("/repo"), Path.of("/wt"))).thenReturn(Optional.of("abc123"));

    boolean pushed =
        new BranchRequests(host, config, reads, position).pushed(TaskRepo.of("shop", "/wt"));

    assertThat(pushed).isTrue();
  }
}
