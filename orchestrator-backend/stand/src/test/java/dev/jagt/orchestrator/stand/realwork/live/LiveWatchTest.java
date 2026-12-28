package dev.jagt.orchestrator.stand.realwork.live;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.stand.StandBoard;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class LiveWatchTest {

  @TempDir private Path dir;

  private final JsonMapper mapper = JsonMapper.builder().build();
  private final StandBoard board = mock(StandBoard.class);
  private final LiveHuman human = mock(LiveHuman.class);
  private final FakeClock clock = new FakeClock();

  @Test
  void stopsNamingTheWallLimitWhenNoTaskFinishes() {
    JsonNode working = mapper.readTree("{\"tasks\": {\"ABC-42\": {\"status\": \"IN_PROGRESS\"}}}");
    when(board.state()).thenReturn(working);

    String stop =
        new LiveWatch(board, human, clock, clock::advance)
            .until(dir.resolve("finish"), Duration.ofSeconds(3));

    assertThat(stop).isEqualTo("stopped: wall limit PT3S");
    verify(human, times(4)).act(working);
  }

  @Test
  void keepsWatchingWhileOneTaskIsStillOpen() {
    when(board.state())
        .thenReturn(
            mapper.readTree(
                "{\"tasks\": {\"ABC-42\": {\"status\": \"DEPLOYED\"},"
                    + " \"ABC-43\": {\"status\": \"CI_POLLING\"}}}"));

    String stop =
        new LiveWatch(board, human, clock, clock::advance)
            .until(dir.resolve("finish"), Duration.ofSeconds(2));

    assertThat(stop).startsWith("stopped: wall limit");
  }

  @Test
  void stopsNamingEveryTaskFinishedOnceAllHaveLanded() {
    when(board.state())
        .thenReturn(
            mapper.readTree(
                "{\"tasks\": {\"ABC-42\": {\"status\": \"DEPLOYED\"},"
                    + " \"ABC-43\": {\"status\": \"DONE\"}}}"));

    String stop =
        new LiveWatch(board, human, clock, clock::advance)
            .until(dir.resolve("finish"), Duration.ofMinutes(40));

    assertThat(stop).isEqualTo("stopped: every task finished");
  }

  @Test
  void doesNotCallAnEmptyBoardFinished() {
    when(board.state()).thenReturn(mapper.readTree("{\"tasks\": {}}"));

    String stop =
        new LiveWatch(board, human, clock, clock::advance)
            .until(dir.resolve("finish"), Duration.ofSeconds(1));

    assertThat(stop).startsWith("stopped: wall limit");
  }

  @Test
  void stopsNamingTheFinishFileWhenItAppears() throws Exception {
    Files.writeString(dir.resolve("finish"), "");

    String stop =
        new LiveWatch(board, human, clock, clock::advance)
            .until(dir.resolve("finish"), Duration.ofMinutes(40));

    assertThat(stop).isEqualTo("stopped: finish file appeared");
  }
}
