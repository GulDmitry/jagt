package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.FixedBugCommits.Commit;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class SpecEditCommitsTest {

  private static final String SHA = "0123456789abcdef0123456789abcdef01234567";

  @Nested
  class CommitsEditingSpecs {
    @Test
    void namesTheCommitAndTheSpecWhereNoArchivedChangeComesWithIt() {
      Commit edit = new Commit(SHA, "Edit", List.of("openspec/specs/board/spec.md"));

      assertThat(SpecEditCommits.defects(edit, (_, _) -> false))
          .containsExactly(
              "012345678 edits openspec/specs/board/spec.md with no archived change in the commit");
    }

    @Test
    void namesEverySpecTheCommitEditsDirectly() {
      Commit edit =
          new Commit(
              SHA, "Edit", List.of("openspec/specs/board/spec.md", "openspec/specs/git/spec.md"));

      assertThat(SpecEditCommits.defects(edit, (_, _) -> false)).hasSize(2);
    }

    @Test
    void passesTheCommitCarryingTheArchivedChange() {
      Commit edit =
          new Commit(
              SHA,
              "Edit",
              List.of(
                  "openspec/specs/board/spec.md",
                  "openspec/changes/archive/2026-12-22-abc-42/proposal.md"));

      assertThat(SpecEditCommits.defects(edit, (_, _) -> false)).isEmpty();
    }

    @Test
    void passesTheCommitChangingOnlyPurposes() {
      Commit edit = new Commit(SHA, "Edit", List.of("openspec/specs/board/spec.md"));

      assertThat(SpecEditCommits.defects(edit, (_, _) -> true)).isEmpty();
    }

    @Test
    void passesTheCommitEditingOnlyTheIndex() {
      Commit edit = new Commit(SHA, "Edit", List.of("openspec/specs/README.md"));

      assertThat(SpecEditCommits.defects(edit, (_, _) -> false)).isEmpty();
    }

    @Test
    void passesTheCommitEditingOneTasksOpenChange() {
      Commit edit = new Commit(SHA, "Edit", List.of("openspec/changes/abc-42/specs/board/spec.md"));

      assertThat(SpecEditCommits.defects(edit, (_, _) -> false)).isEmpty();
    }
  }

  @Nested
  class PurposeOrBlankLineOnlyEdits {
    @Test
    void holdsWhereOnlyThePurposeLineDiffers() {
      String before =
          "# a\n\n## Purpose\nOld line.\n\n## Requirements\n\n### Requirement: A\nText.\n";
      String after =
          "# a\n\n## Purpose\nNew line.\n\n## Requirements\n\n### Requirement: A\nText.\n";

      assertThat(SpecEditCommits.onlyPurposeOrBlankLinesDiffer(before, after)).isTrue();
    }

    @Test
    void holdsWhereOnlyBlankLinesDiffer() {
      String before =
          "# a\n\n## Purpose\nLine.\n\n## Requirements\n\n### Requirement: A\nText.\n\n";
      String after = "# a\n\n## Purpose\nLine.\n\n## Requirements\n### Requirement: A\nText.\n";

      assertThat(SpecEditCommits.onlyPurposeOrBlankLinesDiffer(before, after)).isTrue();
    }

    @Test
    void failsWhereRequirementsDifferToo() {
      String before =
          "# a\n\n## Purpose\nOld line.\n\n## Requirements\n\n### Requirement: A\nText.\n";
      String after =
          "# a\n\n## Purpose\nNew line.\n\n## Requirements\n\n### Requirement: A\nMore.\n";

      assertThat(SpecEditCommits.onlyPurposeOrBlankLinesDiffer(before, after)).isFalse();
    }

    @Test
    void failsWhereTheSpecIsNew() {
      String after =
          "# a\n\n## Purpose\nNew line.\n\n## Requirements\n\n### Requirement: A\nText.\n";

      assertThat(SpecEditCommits.onlyPurposeOrBlankLinesDiffer("", after)).isFalse();
    }

    @Test
    void failsWhereTheSpecIsDeleted() {
      String before =
          "# a\n\n## Purpose\nOld line.\n\n## Requirements\n\n### Requirement: A\nText.\n";

      assertThat(SpecEditCommits.onlyPurposeOrBlankLinesDiffer(before, "")).isFalse();
    }
  }
}
