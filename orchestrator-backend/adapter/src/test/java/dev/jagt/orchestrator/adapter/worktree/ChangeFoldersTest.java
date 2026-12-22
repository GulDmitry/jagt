package dev.jagt.orchestrator.adapter.worktree;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChangeFoldersTest {

  @Test
  void copiesTheSpecsTheConfigAndOnlyTheNamedChange(@TempDir Path worktree) throws IOException {
    Path openspec = Files.createDirectories(worktree.resolve("openspec"));
    Files.createDirectories(openspec.resolve("specs/board"));
    Files.writeString(openspec.resolve("specs/board/spec.md"), "board");
    Files.writeString(openspec.resolve("config.yaml"), "schema: spec-driven");
    Files.createDirectories(openspec.resolve("changes/abc-42/specs/board"));
    Files.writeString(openspec.resolve("changes/abc-42/specs/board/spec.md"), "delta");
    Files.createDirectories(openspec.resolve("changes/xyz-7"));
    Files.createDirectories(openspec.resolve("changes/archive/2026-10-06-old"));

    try (ChangeFolders.Trial copy = ChangeFolders.Trial.of(openspec, "abc-42")) {
      Path folder = copy.directory().resolve("openspec");

      assertThat(folder.resolve("specs/board/spec.md")).hasContent("board");
      assertThat(folder.resolve("config.yaml")).hasContent("schema: spec-driven");
      assertThat(folder.resolve("changes/abc-42/specs/board/spec.md")).hasContent("delta");
      assertThat(folder.resolve("changes/xyz-7")).doesNotExist();
      assertThat(folder.resolve("changes/archive")).doesNotExist();
    }
  }

  @Test
  void removesTheCopyWhenClosed(@TempDir Path worktree) throws IOException {
    Path openspec = worktree.resolve("openspec");
    Files.createDirectories(openspec.resolve("changes/abc-42"));
    Path directory;
    try (ChangeFolders.Trial copy = ChangeFolders.Trial.of(openspec, "abc-42")) {
      directory = copy.directory();
    }

    assertThat(directory).doesNotExist();
  }

  @Test
  void keepsTheFolderNameTheCliReads(@TempDir Path worktree) throws IOException {
    Path openspec = worktree.resolve("specs/openspec");
    Files.createDirectories(openspec.resolve("changes"));

    try (ChangeFolders.Trial copy = ChangeFolders.Trial.of(openspec, "abc-42")) {
      assertThat(copy.directory().resolve("openspec/changes")).isDirectory();
    }
  }
}
