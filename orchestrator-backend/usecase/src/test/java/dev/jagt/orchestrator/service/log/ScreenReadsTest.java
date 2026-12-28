package dev.jagt.orchestrator.service.log;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.protocol.debug.ScreenRead;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ScreenReadsTest {

  private final SessionScreens sessions = mock(SessionScreens.class);
  private final ScreenReads reads = new ScreenReads(sessions);

  @Test
  void returnsOnlyTheLastLinesAsked() {
    when(sessions.screen("ABC-42")).thenReturn(new Reading.Read<>("one\ntwo\nthree"));

    assertThat(reads.screen(new ScreenRead("ABC-42", 2))).isEqualTo("two\nthree");
  }

  @Test
  void returnsWholeScreenWhereItHoldsFewerLinesThanAsked() {
    when(sessions.screen("ABC-42")).thenReturn(new Reading.Read<>("one\ntwo"));

    assertThat(reads.screen(new ScreenRead("ABC-42", null))).isEqualTo("one\ntwo");
  }

  @Test
  void keepsTheNewestCharactersOfScreenPastItsCap() {
    when(sessions.screen("ABC-42"))
        .thenReturn(new Reading.Read<>("a".repeat(ScreenReads.MAX_CHARS) + "tail"));

    assertThat(reads.screen(new ScreenRead("ABC-42", null)))
        .isEqualTo("… 4 earlier characters\n" + "a".repeat(ScreenReads.MAX_CHARS - 4) + "tail");
  }

  @Test
  void saysTaskHasNoScreenWhereNoWindowHoldsIt() {
    when(sessions.screen("ABC-42")).thenReturn(new Reading.Gone<>());

    assertThat(reads.screen(new ScreenRead("ABC-42", null))).isEqualTo("ABC-42 has no screen");
  }

  @Test
  @Tag("scenario:session-stream/a-window-cannot-be-read")
  void saysScreenCouldNotBeReadWhereTheWindowIsThereAndFails() {
    when(sessions.screen("ABC-42")).thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));

    assertThat(reads.screen(new ScreenRead("ABC-42", null)))
        .isEqualTo("ABC-42 screen could not be read: unreadable, failed");
  }
}
