package dev.jagt.orchestrator.guard.check;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.guard.tree.ReadIndex;
import dev.jagt.orchestrator.guard.tree.TreeResolver;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReadFirstTest {

  @Tag("scenario:guards/a-read-in-another-tree")
  @Test
  void refusalNamesTheDocByItsAbsolutePathInTheEditedFilesTree(@TempDir Path tmp)
      throws IOException {
    Files.createDirectories(tmp.resolve("repo/.git"));
    Path root = tmp.resolve("repo").toRealPath();
    Files.createDirectories(root.resolve(".claude/rules"));
    Files.createDirectories(root.resolve("src"));
    Files.writeString(
        root.resolve(".claude/rules/flow.md"),
        """
        ---
        paths:
          - "src/**"
        ---

        Read **[`docs/flow.md`](../../docs/flow.md)** first.
        """);
    Path transcript = Files.writeString(tmp.resolve("session.jsonl"), "{\"type\":\"user\"}\n");
    ReadFirst check = new ReadFirst(new TreeResolver(), new ReadIndex(tmp.resolve("state")));

    var verdict = check.judge(root.resolve("src/Flow.java") + "\t" + transcript);

    assertThat(verdict.toString())
        .contains("Read first: " + root.resolve("docs/flow.md") + " (AGENTS.md");
  }
}
