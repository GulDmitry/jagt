package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.flow.session.Liveness;
import dev.jagt.orchestrator.flow.session.Silence;
import dev.jagt.orchestrator.port.StateEvents.StateWritten;
import dev.jagt.orchestrator.port.host.layout.MarkerPaths;
import dev.jagt.orchestrator.service.log.ReadBounds;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.text.AtomicFiles;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

/**
 * Stops `act` after {@link #STRIKES} tasks in a row the Master moved ended badly; a deploy resets
 * the count.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MasterBrake {

  static final int STRIKES = 3;

  private final MarkerPaths markers;
  private final Map<String, Seen> seen = new HashMap<>();
  private final Set<String> strikes = new LinkedHashSet<>();
  private boolean begun;

  /** Only what happens after this start counts: the first write seeds from what it replaced. */
  @EventListener
  synchronized void observe(StateWritten written) {
    if (!begun) {
      begun = true;
      written.previous().forEach((id, task) -> seen.put(id, Seen.of(task)));
      strikes.addAll(kept());
    }
    Map<String, TaskState> tasks = written.tasks();
    List<Ending> endings = new ArrayList<>();
    tasks.forEach((id, task) -> {
      if (movedByTheMaster(task)) {
        endings.addAll(endings(id, task, seen.getOrDefault(id, new Seen(0, 0))));
      }
      seen.put(id, Seen.of(task));
    });
    seen.keySet().retainAll(tasks.keySet());
    endings.stream().sorted(Comparator.comparingLong(Ending::at)).forEach(this::count);
  }

  public boolean stopped() {
    return Files.exists(markers.actStopped());
  }

  /** True where it was stopped. */
  public synchronized boolean restore() {
    strikes.clear();
    keep();
    try {
      boolean was = Files.deleteIfExists(markers.actStopped());
      log.atInfo().setMessage("master act restored").addKeyValue("previous", was).log();
      return was;
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot remove " + markers.actStopped(), e);
    }
  }

  private static boolean movedByTheMaster(TaskState task) {
    return task.standing().history().stream()
        .anyMatch(step -> step.origin() == ActionOrigin.MASTER);
  }

  private static boolean silenceFollowsTheMaster(TaskState task) {
    return task.standing().history().stream()
            .filter(step -> step.at() <= Liveness.silentSince(task))
            .reduce((_, second) -> second)
            .map(StatusChange::origin)
            .orElse(null)
        == ActionOrigin.MASTER;
  }

  private static List<Ending> endings(String id, TaskState task, Seen was) {
    List<Ending> endings = new ArrayList<>();
    for (StatusChange step : task.standing().history()) {
      if (step.at() <= was.step()) {
        continue;
      }
      switch (step.status()) {
        case DEPLOYED -> endings.add(new Ending(id, step.at(), false, "deployed"));
        case DEPLOY_CONFLICT, REVERTED ->
            endings.add(new Ending(id, step.at(), true, step.status().label()));
        default -> {}
      }
    }
    if (Silence.silent(task)
        && Liveness.silentSince(task) != was.silence()
        && silenceFollowsTheMaster(task)) {
      endings.add(
          new Ending(
              id, Liveness.silentSince(task), true, "silent: " + Silence.silentBecause(task)));
    }
    return endings;
  }

  private void count(Ending ending) {
    if (!ending.bad()) {
      strikes.clear();
      keep();
      return;
    }
    strikes.add(ending.task());
    keep();
    log.atInfo()
        .setMessage("master strike")
        .addKeyValue("task", ending.task())
        .addKeyValue("why", ending.why())
        .addKeyValue("strikes", strikes.size())
        .log();
    if (strikes.size() >= STRIKES) {
      stop();
    }
  }

  private void stop() {
    try {
      AtomicFiles.write(markers.actStopped(), String.join("\n", strikes) + "\n");
      log.atWarn()
          .setMessage("master act stopped")
          .addKeyValue("tasks", List.copyOf(strikes))
          .addKeyValue("cause", STRIKES + " tasks in a row the Master moved ended badly")
          .addKeyValue("effect", "the Master judges until the human runs `act`")
          .log();
    } catch (IOException e) {
      log.atError()
          .setMessage("master act not stopped")
          .addKeyValue("file", markers.actStopped())
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "act keeps pressing")
          .log();
    }
    strikes.clear();
    keep();
  }

  private List<String> kept() {
    try {
      return Files.isRegularFile(markers.actStrikes())
          ? ReadBounds.recordLines(markers.actStrikes())
          : List.of();
    } catch (IOException e) {
      log.atWarn()
          .setMessage("master strikes unread")
          .addKeyValue("file", markers.actStrikes())
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "the count starts again")
          .log();
      return List.of();
    }
  }

  private void keep() {
    try {
      if (strikes.isEmpty()) {
        Files.deleteIfExists(markers.actStrikes());
      } else {
        AtomicFiles.write(markers.actStrikes(), String.join("\n", strikes) + "\n");
      }
    } catch (IOException e) {
      log.atWarn()
          .setMessage("master strikes not kept")
          .addKeyValue("file", markers.actStrikes())
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "a restart forgets the count")
          .log();
    }
  }

  private record Seen(long step, long silence) {

    static Seen of(TaskState task) {
      return new Seen(
          task.standing().history().isEmpty() ? 0 : task.standing().history().getLast().at(),
          Liveness.silentSince(task));
    }
  }

  private record Ending(String task, long at, boolean bad, String why) {}
}
