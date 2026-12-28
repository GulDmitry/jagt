package dev.jagt.orchestrator.startup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.Processes;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("scenario:startup/a-host-with-no-commit-identity")
class GitIdentityTest {

  private final Processes processes = mock(Processes.class);
  private final GitIdentity identity = new GitIdentity(processes);

  @Test
  void notesTheUnsetKeyWithTheCommandThatSetsIt() {
    when(processes.run(
            isNull(),
            any(Duration.class),
            eq(List.of("git", "config", "--global", "--get", "user.name"))))
        .thenReturn(new Processes.Result(0, "Ada\n", ""));
    when(processes.run(
            isNull(),
            any(Duration.class),
            eq(List.of("git", "config", "--global", "--get", "user.email"))))
        .thenReturn(new Processes.Result(1, "", ""));

    assertThat(identity.notes())
        .containsExactly(
            new Problem(
                "git user.email",
                "git user.email is not set for this host, so a task's commit fails."
                    + " Run: git config --global user.email <value>"));
  }

  @Test
  void notesBothKeysWhenNeitherIsSet() {
    when(processes.run(
            isNull(),
            any(Duration.class),
            eq(List.of("git", "config", "--global", "--get", "user.name"))))
        .thenReturn(new Processes.Result(1, "", ""));
    when(processes.run(
            isNull(),
            any(Duration.class),
            eq(List.of("git", "config", "--global", "--get", "user.email"))))
        .thenReturn(new Processes.Result(0, "\n", ""));

    assertThat(identity.notes())
        .extracting(Problem::key)
        .containsExactly("git user.name and user.email");
  }

  @Test
  void notesNothingWhenBothKeysAreSet() {
    when(processes.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(0, "set\n", ""));

    assertThat(identity.notes()).isEmpty();
  }

  @Test
  void notesTheKeyItCouldNotReadWhenGitFails() {
    when(processes.run(isNull(), any(Duration.class), anyList()))
        .thenThrow(new Processes.CommandFailed("git could not start"));

    assertThat(identity.notes())
        .singleElement()
        .satisfies(note -> {
          assertThat(note.key()).isEqualTo("git user.name");
          assertThat(note.text()).contains("could not be read", "git could not start");
        });
  }
}
