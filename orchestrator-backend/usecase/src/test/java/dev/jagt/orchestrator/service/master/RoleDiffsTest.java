package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class RoleDiffsTest {

  private static final String DIFF =
      """
      # api
      diff --git a/src/Main.java b/src/Main.java
      +class Main {}
      diff --git a/docs/guide.md b/docs/guide.md
      +guide
      New files, not in the diff: notes.txt
      """;

  @Test
  void quotesOnlyTheFileDiffsUnderTheRolesPaths() {
    PanelRole docs = new PanelRole("docs", "q", "", List.of("docs/**"), "");

    QuotedRound own = RoleDiffs.scoped(new QuotedRound("", "", DIFF, "", List.of(), ""), docs);

    assertThat(own.diff())
        .isEqualTo(
            """
            # api
            diff --git a/docs/guide.md b/docs/guide.md
            +guide
            New files, not in the diff: notes.txt
            """);
  }

  @Test
  void quotesNoDiffWhenNoFileDiffIsUnderTheRolesPaths() {
    PanelRole sql = new PanelRole("sql", "q", "", List.of("**/*.sql"), "");

    QuotedRound own = RoleDiffs.scoped(new QuotedRound("", "", DIFF, "", List.of(), ""), sql);

    assertThat(own.diff()).isEmpty();
  }

  @Test
  void quotesWholeTheDiffHoldingNoFileDiff() {
    PanelRole sql = new PanelRole("sql", "q", "", List.of("**/*.sql"), "");
    QuotedRound read = new QuotedRound("", "", "# api\n+free text\n", "", List.of(), "");

    QuotedRound own = RoleDiffs.scoped(read, sql);

    assertThat(own.diff()).isEqualTo("# api\n+free text\n");
  }

  @Test
  void quotesTheWholeDiffToRoleWithNoPaths() {
    PanelRole all = new PanelRole("all", "q", "", List.of(), "");
    QuotedRound read = new QuotedRound("", "", DIFF, "", List.of(), "");

    assertThat(RoleDiffs.scoped(read, all)).isSameAs(read);
  }
}
