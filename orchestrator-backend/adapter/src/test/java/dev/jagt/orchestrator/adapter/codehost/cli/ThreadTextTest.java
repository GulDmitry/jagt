package dev.jagt.orchestrator.adapter.codehost.cli;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.codehost.cli.ThreadText.Note;
import java.util.List;
import org.junit.jupiter.api.Test;

class ThreadTextTest {

  @Test
  void keepsAnOverlongThreadsNewestNotesRatherThanItsOpeningComment() {
    String thread =
        ThreadText.of(
            "https://host/mr/9#note_1",
            List.of(
                new Note("bot", "x".repeat(1500)),
                new Note("dev", "y".repeat(1500)),
                new Note("dev", "it is bound"),
                new Note("bot", "then bound the input")));

    assertThat(thread).startsWith("…").endsWith("\ndev: it is bound\nbot: then bound the input");
    assertThat(thread).hasSize(2001);
  }

  @Test
  void cutsEachNoteAtItsFirstSixtyWords() {
    String thread =
        ThreadText.of("link", List.of(new Note("mia", "w ".repeat(70).strip() + " tail")));

    assertThat(thread).isEqualTo("link\nmia: " + "w ".repeat(59) + "w");
  }

  @Test
  void putsEveryNoteOnOneLineWhateverWhitespaceItsBodyHolds() {
    String thread =
        ThreadText.of("link", List.of(new Note("mia", "Why is\n  this\tloop unbounded?")));

    assertThat(thread).isEqualTo("link\nmia: Why is this loop unbounded?");
  }
}
