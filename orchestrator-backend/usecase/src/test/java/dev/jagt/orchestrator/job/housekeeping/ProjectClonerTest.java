package dev.jagt.orchestrator.job.housekeeping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.Processes;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProjectClonerTest {

  private static final String URL = "https://git.example.invalid/shop.git";

  private final Processes processes = mock(Processes.class);
  private final ProjectCloner cloner = new ProjectCloner(processes);

  @TempDir private Path data;

  @Test
  void aCloneThatWorkedLeavesItsFolderAndReportsNoCause() throws IOException {
    Path folder = data.resolve("repos").resolve("shop");
    when(processes.run(
            data.resolve("repos"),
            Duration.ofMinutes(30),
            Map.of("GIT_TERMINAL_PROMPT", "0"),
            List.of("git", "clone", URL, folder.toString())))
        .thenAnswer(_ -> {
          Files.createDirectory(folder);
          return new Processes.Result(0, "", "");
        });

    String cause = cloner.clone(URL, folder);

    assertThat(cause).isNull();
    assertThat(folder).isDirectory();
  }

  @Test
  void aFailedCloneNamesWhatGitSaidOnStderrAndLeavesNoPartialFolder() throws IOException {
    Path folder = data.resolve("shop");
    when(processes.run(any(), any(), any(), anyList()))
        .thenAnswer(_ -> {
          Files.createDirectory(folder);
          return new Processes.Result(128, "cloning", "fatal: repository not found");
        });

    String cause = cloner.clone(URL, folder);

    assertThat(cause).isEqualTo("fatal: repository not found");
    assertThat(folder).doesNotExist();
  }

  @Test
  void aFailedCloneWithNoStderrNamesWhatGitSaidOnStdout() {
    Path folder = data.resolve("shop");
    when(processes.run(any(), any(), any(), anyList()))
        .thenReturn(new Processes.Result(1, "remote refused", ""));

    assertThat(cloner.clone(URL, folder)).isEqualTo("remote refused");
  }

  @Test
  void aFailedCloneThatSaidNothingNamesItsExitCode() {
    Path folder = data.resolve("shop");
    when(processes.run(any(), any(), any(), anyList()))
        .thenReturn(new Processes.Result(128, "", ""));

    assertThat(cloner.clone(URL, folder)).isEqualTo("git clone exit 128");
  }

  @Test
  void aCloneThatCouldNotStartNamesTheFailureAndLeavesNoPartialFolder() {
    Path folder = data.resolve("shop");
    when(processes.run(any(), any(), any(), anyList()))
        .thenThrow(new Processes.CommandFailed("git is not installed"));

    String cause = cloner.clone(URL, folder);

    assertThat(cause).isEqualTo("git is not installed");
    assertThat(folder).doesNotExist();
  }

  @Test
  void aFolderWhoseParentCannotBeMadeNamesTheFailure() throws IOException {
    Path blocker = Files.createFile(data.resolve("repos"));

    String cause = cloner.clone(URL, blocker.resolve("shop"));

    assertThat(cause).isNotBlank();
  }
}
