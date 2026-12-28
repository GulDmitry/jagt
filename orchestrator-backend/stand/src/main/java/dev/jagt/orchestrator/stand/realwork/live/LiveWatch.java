package dev.jagt.orchestrator.stand.realwork.live;

import dev.jagt.orchestrator.stand.StandBoard;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.function.Consumer;
import tools.jackson.databind.JsonNode;

/**
 * Watches a live run, the human acting beside it, until one of three things ends it: the file
 * {@code finish} in the home, every task finished, or the wall limit. It names which.
 */
public final class LiveWatch {

  private static final Set<String> FINISHED = Set.of("DEPLOYED", "REVERTED", "DONE");

  private final StandBoard board;
  private final LiveHuman human;
  private final Clock clock;
  private final Consumer<Duration> pause;

  public LiveWatch(StandBoard board, LiveHuman human, Clock clock, Consumer<Duration> pause) {
    this.board = board;
    this.human = human;
    this.clock = clock;
    this.pause = pause;
  }

  public String until(Path finish, Duration limit) {
    Instant deadline = clock.instant().plus(limit);
    while (true) {
      if (Files.exists(finish)) {
        return "stopped: finish file appeared";
      }
      if (clock.instant().isAfter(deadline)) {
        return "stopped: wall limit " + limit;
      }
      JsonNode state = board.state();
      if (finished(state)) {
        return "stopped: every task finished";
      }
      human.act(state);
      pause.accept(Duration.ofSeconds(1));
    }
  }

  private static boolean finished(JsonNode state) {
    JsonNode tasks = state.path("tasks");
    if (tasks.isEmpty()) {
      return false;
    }
    for (JsonNode task : tasks) {
      if (!FINISHED.contains(task.path("status").asString())) {
        return false;
      }
    }
    return true;
  }
}
