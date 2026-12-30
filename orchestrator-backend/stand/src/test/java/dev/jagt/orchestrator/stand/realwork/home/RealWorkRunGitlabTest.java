package dev.jagt.orchestrator.stand.realwork.home;

import static dev.jagt.orchestrator.stand.realwork.home.TestRealWorkCaseBuilder.realWorkCase;
import static dev.jagt.orchestrator.stand.realwork.home.TestRealWorkRunBuilder.realWorkRun;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.stand.ServerRun;
import dev.jagt.orchestrator.stand.StandBoard;
import dev.jagt.orchestrator.stand.StandFailure;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Expectation;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Host;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class RealWorkRunGitlabTest {

  @TempDir private Path dir;

  private final ServerRun server = mock(ServerRun.class);
  private final StandBoard board = mock(StandBoard.class);
  private final FakeClock clock = new FakeClock();
  private final List<Duration> pauses = new ArrayList<>();

  @BeforeEach
  void serverOverTheTempHomeAndItsBoard() throws Exception {
    when(server.board()).thenReturn(board);
    when(server.root()).thenReturn(dir);
    when(board.state()).thenReturn(JsonMapper.builder().build().readTree("{\"tasks\": {}}"));
  }

  @Test
  void dryGitlabRunRecordsWhatTheSessionHeardOfTheChildJobAndTheOpenThread() throws Exception {
    Files.writeString(
        dir.resolve("heard.log"), "Checks: child-unit-tests failed\nrename the helper\n");
    RealWorkCase work =
        realWorkCase()
            .withHost(Host.GITLAB)
            .withExpects(new Expectation("m", "", "e", "the session heard the thread", ""))
            .build();
    Path record = dir.resolve("out/record.md");

    realWorkRun(work, clock)
        .withTrack(RunTrack.SERVER)
        .withDry(true)
        .build(server, pauses::add)
        .writeTo(record);

    assertThat(Files.readString(record))
        .contains("- the session heard the failing job child-unit-tests")
        .contains("- the session heard the thread");
    verify(board).run("autoreview");
  }

  @ParameterizedTest
  @ValueSource(strings = {"Implement the ticket", "child-unit-tests failed", "rename the helper"})
  void dryGitlabRunFailsNamingWhatTheSessionHeardWhenTheRoundNeverCame(String heard)
      throws Exception {
    Files.writeString(dir.resolve("heard.log"), heard + "\n");
    RealWorkCase work = realWorkCase().withHost(Host.GITLAB).build();
    RealWorkRun run =
        realWorkRun(work, clock)
            .withTrack(RunTrack.SERVER)
            .withDry(true)
            .build(
                server,
                pause -> {
                  pauses.add(pause);
                  clock.advance(pause);
                });
    Path record = dir.resolve("out/record.md");

    assertThatThrownBy(() -> run.writeTo(record))
        .isInstanceOf(StandFailure.class)
        .hasMessageContaining("it heard: " + heard);
    verify(server, never()).passed();
  }
}
