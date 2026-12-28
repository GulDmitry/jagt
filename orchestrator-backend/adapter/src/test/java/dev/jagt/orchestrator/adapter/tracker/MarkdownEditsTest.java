package dev.jagt.orchestrator.adapter.tracker;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class MarkdownEditsTest {

  @Test
  void editsNothingWhereTheKeyNamesNoItem() {
    Optional<String> edited =
        MarkdownEdits.edited("- [ ] ABC-1 first", "ABC-9", MarkdownEdits.Box.CHECKED, "");

    assertThat(edited).isEmpty();
  }

  @Test
  void appendsTheCommentAfterTheBodyOfTheLastItemOfTheFile() {
    Optional<String> edited =
        MarkdownEdits.edited(
            "- [ ] ABC-1 first\n  detail", "ABC-1", MarkdownEdits.Box.KEEP, "note");

    assertThat(edited).contains("- [ ] ABC-1 first\n  detail\n  > note");
  }

  @Test
  void appendsTheCommentBeforeTheBlankLinesThatSeparateTheNextItem() {
    Optional<String> edited =
        MarkdownEdits.edited(
            "- [ ] ABC-1 first\n\n- [ ] ABC-2 second", "ABC-1", MarkdownEdits.Box.KEEP, "note");

    assertThat(edited).contains("- [ ] ABC-1 first\n  > note\n\n- [ ] ABC-2 second");
  }
}
