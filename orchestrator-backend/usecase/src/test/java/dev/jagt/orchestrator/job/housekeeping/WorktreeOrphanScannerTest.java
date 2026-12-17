package dev.jagt.orchestrator.job.housekeeping;

import static dev.jagt.orchestrator.job.housekeeping.TestWorktreeOrphanScannerBuilder.worktreeOrphanScanner;
import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class WorktreeOrphanScannerTest {

  private final Notifications notifications = mock(Notifications.class);
  private final ConfigService config = mock(ConfigService.class);

  @TempDir private Path root;

  private Path repo;
  private WorktreeOrphanScanner scanner;

  @BeforeEach
  void repoWithWorktreesBesideIt() throws IOException {
    repo = Files.createDirectories(root.resolve("demo-repo"));
    StateService state = stateService().withRoot(root).build();
    when(config.load()).thenReturn(worktreeOrphanScanner().withRepo(repo).config());
    scanner =
        worktreeOrphanScanner()
            .build(config, state, orchestratorPaths().withRoot(root).build(), notifications);
  }

  static Stream<Arguments> husks() {
    return Stream.of(
        arguments("the code viewer's files", ".idea/workspace.xml", "<project/>"),
        arguments("what the OS wrote", ".DS_Store", "Bud1"),
        arguments("a build's output", "build/classes/App.class", "cafebabe"),
        arguments("a code viewer build's output", "app/bin/main/App.class", "cafebabe"),
        arguments("a tool's state", ".tool/state/session.json", "{}"),
        arguments("a file a process wrote", "Notes.md", "written after the removal"));
  }

  static Stream<Arguments> copiedSecrets() {
    return Stream.of(
        arguments("with a value", "TOKEN=secret"), arguments("even when it is empty", ""));
  }

  @Test
  void staysSilentAtStartupWhenNothingIsRotting() {
    scanner.run();

    verifyNoInteractions(notifications);
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("husks")
  void deletesAnOrphanWithoutCheckoutOrSecretSilently(String situation, String file, String content)
      throws IOException {
    Path husk = Files.createDirectories(root.resolve("ABC-42-demo"));
    Files.createDirectories(husk.resolve(file).getParent());
    Files.writeString(husk.resolve(file), content);

    scanner.run();

    assertThat(husk).doesNotExist();
    verifyNoInteractions(notifications);
  }

  @Test
  void keepsAnOrphanStillHoldingItsCheckout() throws IOException {
    Path orphan = Files.createDirectories(root.resolve("ABC-43-demo"));
    Files.writeString(
        orphan.resolve(".git"), "gitdir: " + repo.resolve(".git/worktrees/ABC-43-demo") + "\n");
    Files.createDirectories(orphan.resolve(".idea"));

    scanner.run();

    assertThat(orphan).exists();
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("copiedSecrets")
  void keepsAndPingsAnOrphanHoldingCopiedSecret(String situation, String content)
      throws IOException {
    Path orphan = Files.createDirectories(root.resolve("ABC-44-demo"));
    Files.writeString(orphan.resolve(".env"), content);

    scanner.run();

    assertThat(orphan).exists();
    verify(notifications)
        .send(
            argThat(sent ->
                "1 copied secret file(s) left on disk — `worktrees` lists them"
                    .equals(sent.body())));
  }

  @Test
  void pingsAnOrphanStillHoldingTheCheckoutOfCrashedTask() throws IOException {
    Path orphan = Files.createDirectories(root.resolve("ABC-48-demo"));
    Files.writeString(
        orphan.resolve(".git"), "gitdir: " + repo.resolve(".git/worktrees/ABC-48-demo") + "\n");
    Files.writeString(orphan.resolve("notes.txt"), "unsaved work");

    scanner.run();

    verify(notifications)
        .send(
            argThat(sent ->
                "left over from a crashed or abandoned task — `worktrees` lists them"
                    .equals(sent.body())));
  }

  @Test
  void reportsAnEmptyHuskItCouldNotDeleteInsteadOfCallingItGone() throws IOException {
    Path husk = Files.createDirectories(root.resolve("ABC-49-demo"));
    Files.createFile(husk.resolve("empty"));
    Files.setPosixFilePermissions(husk, PosixFilePermissions.fromString("r-xr-xr-x"));

    scanner.run();

    verify(notifications).send(argThat(sent -> "1 orphaned worktree(s)".equals(sent.title())));
  }
}
