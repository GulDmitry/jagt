package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.agent.Sandbox;
import dev.jagt.orchestrator.service.ConfigFile.SandboxConfig;
import dev.jagt.orchestrator.task.repo.NewRepo;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorktreeSandboxTest {

  @Test
  void writesInEveryWorktreeOfTheTaskAndTheGitDirectoryEachCommitsTo() {
    NewRepo web =
        new NewRepo(
            "web",
            new ProjectConfig("/repo/web", "origin/main", "dev", List.of()),
            Path.of("/repo/web"),
            Path.of("/w/ABC-42"),
            Path.of("/repo/web/.git"),
            "origin/main",
            "git@host:g/web.git",
            true);
    NewRepo api =
        new NewRepo(
            "api",
            new ProjectConfig("/repo/api", "origin/main", "dev", List.of()),
            Path.of("/repo/api"),
            Path.of("/w/ABC-42-api"),
            Path.of("/repo/api/.git"),
            "origin/main",
            "git@host:g/api.git",
            false);

    Sandbox sandbox =
        WorktreeSandbox.of(
            SandboxConfig.defaults().withEnabled(true),
            List.of(web, api),
            Path.of("/h/me"),
            Path.of("/tmp"),
            List.of());

    assertThat(sandbox.writable())
        .contains(
            Path.of("/w/ABC-42"),
            Path.of("/repo/web/.git"),
            Path.of("/w/ABC-42-api"),
            Path.of("/repo/api/.git"));
  }

  @Test
  void writesInEveryWorktreeAlreadyCutAndTheGitDirectoryEachSharesWith(@TempDir Path root)
      throws Exception {
    Path web = Files.createDirectories(root.resolve("w/web"));
    Path api = Files.createDirectories(root.resolve("w/api"));
    Files.writeString(web.resolve(".git"), "gitdir: /repo/web/.git/worktrees/web\n");
    Files.writeString(api.resolve(".git"), "gitdir: /repo/api/.git/worktrees/api\n");

    Sandbox sandbox =
        WorktreeSandbox.cut(
            SandboxConfig.defaults().withEnabled(true),
            List.of(web, api),
            Path.of("/h/me"),
            Path.of("/tmp"),
            List.of());

    assertThat(sandbox.writable())
        .contains(
            WorktreeSandbox.real(web),
            WorktreeSandbox.real(api),
            Path.of("/repo/web/.git"),
            Path.of("/repo/api/.git"));
  }

  @Test
  void writesInTheUsersTempDirectoryWhereJvmOpensItsAttachSocket() {
    Sandbox sandbox =
        WorktreeSandbox.of(
            SandboxConfig.defaults().withEnabled(true),
            List.of(),
            Path.of("/h/me"),
            Path.of("/users-temp/T"),
            List.of());

    assertThat(sandbox.writable()).contains(Path.of("/users-temp/T"));
  }

  @Test
  void addsTheConfiguredPathsToTheHostsToolStateWithTheHomeExpanded() {
    Sandbox sandbox =
        WorktreeSandbox.of(
            SandboxConfig.defaults().withEnabled(true).withAllowWrite(List.of("~/www/specs")),
            List.of(),
            Path.of("/h/me"),
            Path.of("/tmp"),
            List.of(Path.of("/h/me/.tool-cache")));

    assertThat(sandbox.writable())
        .contains(Path.of("/h/me/.tool-cache"), Path.of("/h/me/www/specs"));
  }

  @Test
  void allowsTheDirectorySymlinkedPathResolvesTo(@TempDir Path root) throws Exception {
    Path target = Files.createDirectory(root.resolve("target"));
    Files.createSymbolicLink(root.resolve("link"), target);

    Sandbox sandbox =
        WorktreeSandbox.of(
            SandboxConfig.defaults().withEnabled(true).withAllowWrite(List.of(root + "/link")),
            List.of(),
            Path.of("/h/me"),
            Path.of("/tmp"),
            List.of());

    assertThat(sandbox.writable())
        .contains(target.toRealPath())
        .doesNotContain(root.resolve("link"));
  }

  @Test
  void runsTheConfiguredCommandsOutsideTheSandboxBesideTheSshRemotes() {
    Sandbox sandbox =
        WorktreeSandbox.of(
            SandboxConfig.defaults().withEnabled(true).withExcludedCommands(List.of("~/bin/db *")),
            List.of(),
            Path.of("/h/me"),
            Path.of("/tmp"),
            List.of());

    assertThat(sandbox.excludedCommands()).contains("git push *", "ssh *", "~/bin/db *");
  }

  @Test
  void confinesNothingWhenTheSandboxIsTurnedOff() {
    Sandbox sandbox =
        WorktreeSandbox.of(
            SandboxConfig.defaults().withEnabled(false),
            List.of(),
            Path.of("/h/me"),
            Path.of("/tmp"),
            List.of());

    assertThat(sandbox).isEqualTo(Sandbox.off());
  }

  @Test
  void confinesNothingUnlessTheSandboxIsTurnedOn() {
    Sandbox sandbox =
        WorktreeSandbox.of(
            SandboxConfig.defaults(), List.of(), Path.of("/h/me"), Path.of("/tmp"), List.of());

    assertThat(sandbox).isEqualTo(Sandbox.off());
  }

  @Test
  void writesInScratchFolderWhereThereIsNoRepositoryToWriteIn() {
    Sandbox sandbox =
        WorktreeSandbox.scratch(
            SandboxConfig.defaults().withEnabled(true),
            Path.of("/w/scratch/ABC-42"),
            Path.of("/h/me"),
            Path.of("/tmp"),
            List.of());

    assertThat(sandbox.writable()).contains(Path.of("/w/scratch/ABC-42"));
  }

  @Test
  void grantsNoGitDirectoryWhereTheGitFileNamesNoWorktreePointer(@TempDir Path root)
      throws Exception {
    Path web = Files.createDirectories(root.resolve("w/web"));
    Files.writeString(web.resolve(".git"), "1234567/other/a/b/c\n");

    Sandbox sandbox =
        WorktreeSandbox.cut(
            SandboxConfig.defaults().withEnabled(true),
            List.of(web),
            Path.of("/h/me"),
            Path.of("/tmp"),
            List.of());

    assertThat(sandbox.writable()).doesNotContain(Path.of("/other/a"));
  }
}
