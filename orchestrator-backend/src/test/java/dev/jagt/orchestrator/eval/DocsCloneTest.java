package dev.jagt.orchestrator.eval;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DocsCloneTest {

  @Test
  void cloneHoldsTheWorkingTreeOfTrackedFilesWithoutTheCases(@TempDir Path repository)
      throws Exception {
    EvalGit.run(repository, "init", "-q");
    Files.writeString(repository.resolve("AGENTS.md"), "committed");
    Files.createDirectories(repository.resolve("docs/eval"));
    Files.writeString(repository.resolve("docs/eval/01-a.yml"), "answer");
    Files.writeString(repository.resolve("untracked.md"), "not in a clone");
    EvalGit.run(repository, "add", "AGENTS.md", "docs/eval/01-a.yml");
    Files.writeString(repository.resolve("AGENTS.md"), "edited");

    try (DocsClone clone = DocsClone.of(repository)) {
      assertThat(clone.root().resolve("AGENTS.md")).hasContent("edited");
      assertThat(clone.root().resolve("docs/eval")).doesNotExist();
      assertThat(clone.root().resolve("untracked.md")).doesNotExist();
    }
  }

  @Test
  void closingTheCloneRemovesItsFiles(@TempDir Path repository) throws Exception {
    EvalGit.run(repository, "init", "-q");
    Files.writeString(repository.resolve("AGENTS.md"), "x");
    EvalGit.run(repository, "add", "AGENTS.md");
    Path root;
    try (DocsClone clone = DocsClone.of(repository)) {
      root = clone.root();
    }

    assertThat(root).doesNotExist();
  }
}
