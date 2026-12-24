package dev.jagt.orchestrator.task.ticket;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.ticket.TrackerEventWrite.Mode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TrackerEventWriteTest {

  @ParameterizedTest
  @ValueSource(strings = {"post", "POST", " Post "})
  void postsOnlyWhenTheModeIsSpelledPost(String word) {

    assertThat(Mode.of(word)).isEqualTo(Mode.POST);
  }

  @ParameterizedTest
  @ValueSource(strings = {"draft", "", "  ", "posted", "auto", "yes"})
  void draftsWhateverElseTheModeSays(String word) {

    assertThat(Mode.of(word)).isEqualTo(Mode.DRAFT);
  }

  @Test
  void eventNobodyConfiguredWritesNothingAndDrafts() {

    assertThat(TrackerEventWrite.NONE.write().isEmpty()).isTrue();
    assertThat(TrackerEventWrite.NONE.mode()).isEqualTo(Mode.DRAFT);
  }

  @Test
  void namesTheFiveEventsByTheirConfigKeys() {

    assertThat(TrackerEvent.ids())
        .containsExactly("taken", "requestOpened", "deployed", "done", "stopped");
  }
}
