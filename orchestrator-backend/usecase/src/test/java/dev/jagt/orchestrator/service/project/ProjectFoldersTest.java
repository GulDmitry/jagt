package dev.jagt.orchestrator.service.project;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProjectFoldersTest {

  @TempDir private Path root;

  @Test
  void listsRepositoriesBeforeOtherFoldersAndLeavesOutFilesAndHiddenFolders() throws Exception {
    Files.createDirectories(root.resolve("notes"));
    Files.createDirectories(root.resolve("billing/.git"));
    Files.createDirectories(root.resolve(".cache"));
    Files.writeString(root.resolve("todo.txt"), "");

    assertThat(new ProjectFolders(FakeHost.machine()).under(root + "/"))
        .containsExactly(
            new ProjectFolders.Folder("billing", true), new ProjectFolders.Folder("notes", false));
  }

  @Test
  void listsOnlyTheFoldersStartingWithWhatFollowsTheLastSlash() throws Exception {
    Files.createDirectories(root.resolve("billing"));
    Files.createDirectories(root.resolve("Billboard"));
    Files.createDirectories(root.resolve("notes"));

    assertThat(new ProjectFolders(FakeHost.machine()).under(root + "/bil"))
        .extracting(ProjectFolders.Folder::name)
        .containsExactly("Billboard", "billing");
  }

  @Test
  void listsNothingWhereTheTypedFolderDoesNotExistOrNoSlashWasTyped() {
    assertThat(new ProjectFolders(FakeHost.machine()).under(root + "/missing/x")).isEmpty();
    assertThat(new ProjectFolders(FakeHost.machine()).under("wor")).isEmpty();
  }

  @Test
  void listsHiddenFoldersOnlyWhereTheTypedPrefixStartsWithDot() throws Exception {
    Files.createDirectories(root.resolve(".config"));

    assertThat(new ProjectFolders(FakeHost.machine()).under(root + "/.c"))
        .extracting(ProjectFolders.Folder::name)
        .containsExactly(".config");
  }
}
