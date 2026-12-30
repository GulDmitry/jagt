package dev.jagt.orchestrator.stand.realwork.home;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.stand.StandFailure;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Arrival;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Expectation;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Host;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Track;
import java.util.List;
import org.junit.jupiter.api.Test;

class RealWorkRecordTest {

  @Test
  void setsWhatTheCaseOwesBesideWhatTheRunShowed() {
    RealWorkCase work =
        new RealWorkCase(
            "Z1",
            "Invented",
            Track.BOTH,
            List.of(),
            new Arrival(List.of("ABC-42 — Members"), "", ""),
            new Expectation("one question", "drop it", "NEEDS INPUT", "", ""),
            Host.COMMAND,
            List.of());

    String text =
        new RealWorkRecord(work, RunTrack.DESKTOP, List.of("task abc-42: REVIEW_PENDING")).text();

    assertThat(text)
        .isEqualTo(
            """
            # Z1 on the desktop track

            must: one question
            human: drop it
            end: NEEDS INPUT

            ## Observed

            - task abc-42: REVIEW_PENDING
            """);
  }

  @Test
  void leavesTheHumansAnswerOutWhenTheCaseEndsInNoQuestion() {
    RealWorkCase work =
        new RealWorkCase(
            "Z1",
            "Invented",
            Track.BOTH,
            List.of(),
            new Arrival(List.of("ABC-42 — Members"), "", ""),
            new Expectation("fixes it", "", "DEPLOYED", "", ""),
            Host.COMMAND,
            List.of());

    String text = new RealWorkRecord(work, RunTrack.SERVER, List.of()).text();

    assertThat(text).doesNotContain("human:");
  }

  @Test
  void refusesTrackNoStarterIsNamedAfter() {
    assertThatThrownBy(() -> RunTrack.named("cloud"))
        .isInstanceOf(StandFailure.class)
        .hasMessage("no real-work track is named cloud");
  }
}
