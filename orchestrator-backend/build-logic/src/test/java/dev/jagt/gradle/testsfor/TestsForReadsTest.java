package dev.jagt.gradle.testsfor;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TestsForReadsTest {

  @Test
  void readsThePointersTargetWhenChangedPathMatchesItsGlob(@TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(
                ".claude/rules/board.md",
                "---\npaths:\n  - \"board/**\"\n---\n\n"
                    + "Read [`b`](../../openspec/specs/board/spec.md).\n")
            .file("board/app.js", "x")
            .settings()
            .tracked();

    List<String> reads = testsFor.reads(List.of("board/app.js"));

    assertThat(reads).containsExactly("openspec/specs/board/spec.md");
  }

  @Test
  void readsTheRequirementAnchorWhoseGovernsGlobMatchesTheChangedPath(@TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(
                "openspec/specs/board/spec.md",
                "### Requirement: A card shows its task\nText.\nGoverns: `board/**`\n"
                    + "### Requirement: A report is read\nText.\nGoverns: `docs/**`\n")
            .file("board/app.js", "x")
            .settings()
            .tracked();

    List<String> reads = testsFor.reads(List.of("board/app.js"));

    assertThat(reads)
        .containsExactly("openspec/specs/board/spec.md#A card shows its task");
  }

  @Test
  void readsTheCapabilityPageWhoseIndexGlobMatchesTheChangedPath(@TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file("openspec/specs/governs.md", "| board | `board/**` |\n| report | `docs/**` |\n")
            .file("openspec/specs/board/spec.md", "### Requirement: A card shows its task\nText.\n")
            .file("board/app.js", "x")
            .settings()
            .tracked();

    List<String> reads = testsFor.reads(List.of("board/app.js"));

    assertThat(reads).containsExactly("openspec/specs/board/spec.md");
  }

  @Test
  void readsOnlyTheAnchorWhenOneRequirementOfTheIndexedCapabilityNarrowsIt(@TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file("openspec/specs/governs.md", "| board | `board/**` |\n")
            .file(
                "openspec/specs/board/spec.md",
                "### Requirement: A card shows its task\nText.\nGoverns: `board/app.js`\n")
            .file("board/app.js", "x")
            .settings()
            .tracked();

    List<String> reads = testsFor.reads(List.of("board/app.js"));

    assertThat(reads)
        .containsExactly("openspec/specs/board/spec.md#A card shows its task");
  }

  @Test
  void readsNothingWhenNoPointerGlobMatchesTheChangedPath(@TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(
                ".claude/rules/board.md",
                "---\npaths:\n  - \"board/**\"\n---\n\n"
                    + "Read [`b`](../../openspec/specs/board/spec.md).\n")
            .file("docs/x.md", "x")
            .settings()
            .tracked();

    List<String> reads = testsFor.reads(List.of("docs/x.md"));

    assertThat(reads).isEmpty();
  }

  @Test
  void readsTheTargetOnceWhenTwoChangedPathsMatchOnePointer(@TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(
                ".claude/rules/board.md",
                "---\npaths:\n  - \"board/**\"\n---\n\n"
                    + "Read [`b`](../../openspec/specs/board/spec.md).\n")
            .file("board/a.js", "x")
            .file("board/b.js", "x")
            .settings()
            .tracked();

    List<String> reads = testsFor.reads(List.of("board/a.js", "board/b.js"));

    assertThat(reads).containsExactly("openspec/specs/board/spec.md");
  }
}
