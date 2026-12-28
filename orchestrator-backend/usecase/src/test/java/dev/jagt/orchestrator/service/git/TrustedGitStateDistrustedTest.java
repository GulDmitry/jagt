package dev.jagt.orchestrator.service.git;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.repo.GitTrust;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TrustedGitStateDistrustedTest {

  private final RepositoryReads repositoryReads = mock(RepositoryReads.class);

  private final TaskState trustingNothing =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED)
          .gate(gb -> gb.gitTrust(GitTrust.of(Map.of())))
          .build();

  @TempDir private Path root;

  private StateService state;
  private TrustedGitState trusted;

  @BeforeEach
  void readsTrustOverTheTempState() {
    state = stateService().withRoot(root).build();
    trusted = new TrustedGitState(state, repositoryReads);
    state.putTask("ABC-42", trustingNothing);
  }

  @Test
  void answersWhatChangedWhereGitObeysSomethingNew() {
    when(repositoryReads.gitState(List.of(Path.of("/wt"))))
        .thenReturn(Map.of("core.fsmonitor in /r/.git/config", "a1"));

    assertThat(trusted.distrusted("ABC-42"))
        .isEqualTo(
            new Reading.Read<>(
                "git config or hooks changed since trusted: core.fsmonitor in"
                    + " /r/.git/config added — read them in the Diff tab, trust adopts them"));
  }

  @Test
  void answersGoneWhereGitObeysWhatWasTrusted() {
    when(repositoryReads.gitState(List.of(Path.of("/wt")))).thenReturn(Map.of());

    assertThat(trusted.distrusted("ABC-42")).isEqualTo(new Reading.Gone<>());
  }

  @Tag("scenario:git-trust/git-cannot-be-read")
  @Test
  void answersUnreadableWithoutParkingWhereGitStateCannotBeRead() {
    when(repositoryReads.gitState(any()))
        .thenThrow(new IllegalStateException("git rev-parse in /wt failed"));

    assertThat(trusted.distrusted("ABC-42"))
        .isEqualTo(new Reading.Unreadable<>(Observation.Cause.FAILED));
    assertThat(state.task("ABC-42").orElseThrow().gate().gitStateChanged()).isFalse();
  }
}
