package dev.jagt.orchestrator.service.worktree;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class WorktreeFilesTest {

  @Nested
  class InstallFolderClones {
    @Test
    void clonesTheFolderWithItsLinksIntoTheWorktree(@TempDir Path root) throws Exception {
      Path project = root.resolve("repo");
      Files.createDirectories(project.resolve("vendor").resolve("lib"));
      Files.writeString(project.resolve("vendor").resolve("lib").resolve("a.php"), "<?php");
      Files.createSymbolicLink(project.resolve("vendor").resolve("bin"), Path.of("lib"));
      Path worktree = Files.createDirectories(root.resolve("wt"));

      WorktreeFiles.cloneFolders(project, worktree, List.of("vendor"));

      assertThat(worktree.resolve("vendor").resolve("lib").resolve("a.php")).hasContent("<?php");
      assertThat(Files.readSymbolicLink(worktree.resolve("vendor").resolve("bin")))
          .isEqualTo(Path.of("lib"));
    }

    @Test
    void keepsTheFileTheWorktreeAlreadyHoldsWhenCloningFolders(@TempDir Path root)
        throws Exception {
      Path project = root.resolve("repo");
      Files.createDirectories(project.resolve("vendor"));
      Files.writeString(project.resolve("vendor").resolve("a.php"), "installed");
      Path worktree = Files.createDirectories(root.resolve("wt").resolve("vendor"));
      Files.writeString(worktree.resolve("a.php"), "tracked");

      WorktreeFiles.cloneFolders(project, root.resolve("wt"), List.of("vendor"));

      assertThat(worktree.resolve("a.php")).hasContent("tracked");
    }

    @Test
    void skipsFolderTheInstallDidNotFill(@TempDir Path root) throws Exception {
      Path project = Files.createDirectories(root.resolve("repo"));
      Path worktree = Files.createDirectories(root.resolve("wt"));

      WorktreeFiles.cloneFolders(project, worktree, List.of("vendor"));

      assertThat(worktree.resolve("vendor")).doesNotExist();
    }

    @ParameterizedTest
    @ValueSource(strings = {"../outside", "/etc", ".", "a/../.."})
    void refusesFolderOutsideTheProject(String folder, @TempDir Path root) throws Exception {
      Path project = Files.createDirectories(root.resolve("repo"));
      Path worktree = Files.createDirectories(root.resolve("wt"));

      assertThatThrownBy(() -> WorktreeFiles.cloneFolders(project, worktree, List.of(folder)))
          .isInstanceOf(IllegalArgumentException.class);
    }
  }

  @Nested
  class EditorFileCopies {
    @Test
    void copiesTheEditorsFilesAndDirectoriesIntoTheWorktree(@TempDir Path root) throws Exception {
      Path project = root.resolve("repo");
      Files.createDirectories(project.resolve(".editor").resolve("runs"));
      Files.writeString(
          project.resolve(".editor").resolve("runs").resolve("App.xml"), "<configuration/>");
      Files.writeString(project.resolve(".editor").resolve("db.xml"), "<db/>");
      Path worktree = root.resolve("ABC-1-repo");

      WorktreeFiles.copyProjectFiles(project, worktree, List.of(".editor/runs", ".editor/db.xml"));

      assertThat(worktree.resolve(".editor").resolve("runs").resolve("App.xml"))
          .hasContent("<configuration/>");
      assertThat(worktree.resolve(".editor").resolve("db.xml")).hasContent("<db/>");
    }

    @Test
    void keepsTheFileTheWorktreeAlreadyHoldsRatherThanOverwriteTrackedOne(@TempDir Path root)
        throws Exception {
      Path project = root.resolve("repo");
      Files.createDirectories(project.resolve(".editor"));
      Files.writeString(project.resolve(".editor").resolve("db.xml"), "<local/>");
      Path worktree = root.resolve("ABC-1-repo");
      Files.createDirectories(worktree.resolve(".editor"));
      Files.writeString(worktree.resolve(".editor").resolve("db.xml"), "<tracked/>");

      WorktreeFiles.copyProjectFiles(project, worktree, List.of(".editor/db.xml"));

      assertThat(worktree.resolve(".editor").resolve("db.xml")).hasContent("<tracked/>");
    }

    @Test
    void doesNotFailWhenTheProjectHasNoneOfTheEditorsFiles(@TempDir Path root) {
      Path project = root.resolve("repo");
      Path worktree = root.resolve("ABC-1-repo");

      WorktreeFiles.copyProjectFiles(project, worktree, List.of(".editor/runs"));

      assertThat(worktree.resolve(".editor")).doesNotExist();
    }

    @Test
    void copiesNoLocalFileOutOfWhatTheEditorWrote(@TempDir Path root) throws Exception {
      Path base = root.resolve("base");
      Files.createDirectories(base.resolve(".idea"));
      Files.writeString(base.resolve(".idea/.env"), "IGNORED=1");
      Path wt = root.resolve("wt");
      Files.createDirectories(wt);
      LocalFiles.copyLocalFiles(base, wt, List.of("**/.env"));

      assertThat(wt.resolve(".idea/.env")).doesNotExist();
    }

    @Test
    void copiesAnEmptyDirectoryOfTheEditorsFilesToo(@TempDir Path root) throws Exception {
      Path project = root.resolve("repo");
      Files.createDirectories(project.resolve(".editor").resolve("runs").resolve("empty"));
      Path worktree = root.resolve("ABC-1-repo");

      WorktreeFiles.copyProjectFiles(project, worktree, List.of(".editor/runs"));

      assertThat(worktree.resolve(".editor").resolve("runs").resolve("empty")).isDirectory();
    }

    @Test
    void copiesTheNamedFilesTheSourceHoldsAndSkipsTheOnesItLacks(@TempDir Path root)
        throws Exception {
      Path from = Files.createDirectories(root.resolve("scratch"));
      Path to = Files.createDirectories(root.resolve("worktree"));
      Files.writeString(from.resolve("plan.md"), "the plan");
      Files.writeString(to.resolve("plan.md"), "an older plan");

      WorktreeFiles.copyFiles(from, to, List.of("plan.md", "task_notes.md"));

      assertThat(to.resolve("plan.md")).hasContent("the plan");
      assertThat(to.resolve("task_notes.md")).doesNotExist();
    }
  }

  @Nested
  class LocalFileGlobs {
    @Test
    void copiesLocalFilesMatchingGlobsSkippingHeavyDirs(@TempDir Path root) throws Exception {
      Path base = root.resolve("base");
      Files.createDirectories(base.resolve("app"));
      Files.writeString(base.resolve("app/.env"), "SECRET=1");
      Files.createDirectories(base.resolve("lib"));
      Files.writeString(base.resolve("lib/key.pem"), "PEM");
      Files.createDirectories(base.resolve("node_modules"));
      Files.writeString(base.resolve("node_modules/.env"), "IGNORED=1");
      Path wt = root.resolve("wt");
      Files.createDirectories(wt);

      LocalFiles.copyLocalFiles(base, wt, List.of("**/.env", "**/*.pem"));

      assertThat(wt.resolve("app/.env")).exists().hasContent("SECRET=1");
      assertThat(wt.resolve("lib/key.pem")).exists().hasContent("PEM");
      assertThat(wt.resolve("node_modules/.env")).doesNotExist();
    }

    @Test
    void leavesFileTheCheckoutAlreadyProvidedAsGitWroteIt(@TempDir Path root) throws Exception {
      Path base = root.resolve("base");
      Files.createDirectories(base);
      Files.writeString(base.resolve(".env"), "LOCALLY EDITED");
      Path wt = root.resolve("wt");
      Files.createDirectories(wt);
      Files.writeString(wt.resolve(".env"), "AS COMMITTED");

      LocalFiles.copyLocalFiles(base, wt, List.of("**/.env"));

      assertThat(wt.resolve(".env")).hasContent("AS COMMITTED");
    }

    @Test
    void copiesTheEnvFileSingleModuleRepositoryKeepsAtItsRoot(@TempDir Path root) throws Exception {
      Path base = root.resolve("base");
      Files.createDirectories(base);
      Files.writeString(base.resolve(".env"), "SECRET=1");
      Path wt = root.resolve("wt");
      Files.createDirectories(wt);

      LocalFiles.copyLocalFiles(base, wt, List.of("**/.env"));

      assertThat(wt.resolve(".env")).exists().hasContent("SECRET=1");
    }

    @Test
    void copiesNothingWithoutFailingWhenGlobsDirectoryIsAbsent(@TempDir Path root)
        throws Exception {
      Path base = root.resolve("base");
      Files.createDirectories(base.resolve("src"));
      Files.writeString(base.resolve("src/Main.java"), "class Main {}");
      Path wt = root.resolve("wt");
      Files.createDirectories(wt);

      LocalFiles.copyLocalFiles(base, wt, List.of("vendor/**"));

      assertThat(wt.resolve("vendor")).doesNotExist();
    }

    @Test
    void copiesNoLocalFileThatNoGlobMatches(@TempDir Path root) throws Exception {
      Path base = Files.createDirectories(root.resolve("base"));
      Path wt = Files.createDirectories(root.resolve("wt"));
      Files.writeString(base.resolve(".env"), "SECRET=1");
      Files.writeString(base.resolve("notes.txt"), "mine");

      LocalFiles.copyLocalFiles(base, wt, List.of("**/.env"));

      assertThat(wt.resolve(".env")).exists();
      assertThat(wt.resolve("notes.txt")).doesNotExist();
    }

    @Test
    void readsNoMatcherFromBlankOrAbsentGlob() {
      assertThat(LocalFiles.localFileMatchers(java.util.Arrays.asList("**/.env", null, " ")))
          .hasSize(2);
    }
  }

  @Nested
  class GitExcludeEntries {
    @Test
    void keepsJagtsOwnPlumbingOutOfEveryWorktreesGitStatus(@TempDir Path gitCommonDir)
        throws Exception {
      Files.createDirectories(gitCommonDir.resolve("info"));
      Files.writeString(gitCommonDir.resolve("info").resolve("exclude"), "*.local\n");

      WorktreeFiles.excludeOrchestratorPlumbing(gitCommonDir, mock(AgentFiles.class));

      assertThat(Files.readString(gitCommonDir.resolve("info").resolve("exclude")))
          .contains(
              "*.local", "task_context.md", "plan.md", "master-review.md", "AGENTS.md", ".jagt/");
    }

    @Test
    void keepsEveryRolesReportAndTheFlowEvidenceOutOfEveryWorktreesGitStatus(
        @TempDir Path gitCommonDir) throws Exception {
      WorktreeFiles.excludeOrchestratorPlumbing(gitCommonDir, mock(AgentFiles.class));

      assertThat(Files.readAllLines(gitCommonDir.resolve("info").resolve("exclude")))
          .contains("/*-report.md", "/acceptance/");
    }

    @Test
    void keepsTheActiveAgentsOwnFilesOutOfEveryWorktreesGitStatus(@TempDir Path gitCommonDir)
        throws Exception {
      AgentFiles runtime = mock(AgentFiles.class);
      when(runtime.statusExclusions()).thenReturn(List.of(".acme.json", ".acme/"));

      WorktreeFiles.excludeOrchestratorPlumbing(gitCommonDir, runtime);

      assertThat(Files.readString(gitCommonDir.resolve("info").resolve("exclude")))
          .contains(".acme.json", ".acme/");
    }

    @Test
    void keepsTheIdeFilesCopiedIntoWorktreeOutOfEveryWorktreesGitStatus(@TempDir Path gitCommonDir)
        throws Exception {
      WorktreeFiles.excludeOrchestratorPlumbing(gitCommonDir, mock(AgentFiles.class));

      assertThat(Files.readString(gitCommonDir.resolve("info").resolve("exclude")))
          .contains(".run", ".idea/runConfigurations", ".vscode/launch.json");
    }

    @Test
    void addsNothingTwiceWhenTheProjectIsInitialisedAgain(@TempDir Path gitCommonDir)
        throws Exception {
      WorktreeFiles.excludeOrchestratorPlumbing(gitCommonDir, mock(AgentFiles.class));
      WorktreeFiles.excludeOrchestratorPlumbing(gitCommonDir, mock(AgentFiles.class));

      assertThat(Files.readString(gitCommonDir.resolve("info").resolve("exclude")))
          .containsOnlyOnce("task_context.md");
    }

    @Test
    void countsTheActiveAgentsOwnConfigAsGeneratedRatherThanTheAgentsWork() {
      AgentFiles runtime = mock(AgentFiles.class);
      when(runtime.generatedFiles()).thenReturn(List.of(".acme.json"));

      assertThat(WorktreeFiles.generated(runtime)).contains(".acme.json", "task_context.md");
    }

    @Test
    void startsTheFirstAdditionOnLineOfItsOwnWhereTheExcludeFileEndsWithoutNewline(
        @TempDir Path gitCommonDir) throws Exception {
      Files.createDirectories(gitCommonDir.resolve("info"));
      Files.writeString(gitCommonDir.resolve("info").resolve("exclude"), "*.local");

      WorktreeFiles.excludeOrchestratorPlumbing(gitCommonDir, mock(AgentFiles.class));

      assertThat(Files.readString(gitCommonDir.resolve("info").resolve("exclude")))
          .startsWith("*.local\n")
          .doesNotContain("*.localmcp_client.js");
    }

    @Test
    void leavesNoBlankLineBetweenWhatTheExcludeFileHeldAndWhatIsAdded(@TempDir Path gitCommonDir)
        throws Exception {
      Files.createDirectories(gitCommonDir.resolve("info"));
      Files.writeString(gitCommonDir.resolve("info").resolve("exclude"), "*.local\n");

      WorktreeFiles.excludeOrchestratorPlumbing(gitCommonDir, mock(AgentFiles.class));

      assertThat(Files.readString(gitCommonDir.resolve("info").resolve("exclude")))
          .startsWith("*.local\nmcp_client.js")
          .doesNotContain("\n\n");
    }
  }
}
