package dev.jagt.orchestrator.task.plan;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("scenario:board-workspace/options-stand-as-chips-under-the-question")
class NoteChoicesTest {

  @Test
  void readsEachOptionAndThePickFromTheNotes() {
    NoteChoices choices = NoteChoices.parse("question:\noption: 3\noption: 5\npick: 5\n");

    assertThat(choices.options()).containsExactly("3", "5");
    assertThat(choices.pick()).isEqualTo("5");
  }

  @Test
  void dropsTheCostAfterTheDashAndReadsBulletedLines() {
    NoteChoices choices =
        NoteChoices.parse("- option: retry 3 — cheap\n- option: retry 5 — slow\n- pick: retry 3\n");

    assertThat(choices.options()).containsExactly("retry 3", "retry 5");
    assertThat(choices.pick()).isEqualTo("retry 3");
  }

  @Test
  void dropsOptionsWhoseAnswerIsEmptyOrOnlyCost() {
    NoteChoices choices = NoteChoices.parse("option:\noption: — free\noption: 3\n");

    assertThat(choices.options()).containsExactly("3");
  }

  @Test
  void picksNothingWhenThePickNamesNoOption() {
    NoteChoices choices = NoteChoices.parse("option: 3\noption: 5\npick: 7\n");

    assertThat(choices.pick()).isNull();
  }

  @Test
  void offersNothingWhenTheNotesWriteNoOption() {
    NoteChoices choices = NoteChoices.parse("decided: keep the cache\npick: 5\n");

    assertThat(choices).isEqualTo(NoteChoices.NONE);
  }
}
