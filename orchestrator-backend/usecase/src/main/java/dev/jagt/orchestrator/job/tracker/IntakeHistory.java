package dev.jagt.orchestrator.job.tracker;

import dev.jagt.orchestrator.flow.role.Point;
import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.port.host.layout.MarkerPaths;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.log.ReadBounds;
import dev.jagt.orchestrator.service.task.FinishedTasks;
import dev.jagt.orchestrator.task.ticket.TicketScreen;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * The keys intake may not take again: the tasks jagt holds and the ones it finished. A turned-away
 * key is tried again every poll, since its cause may be fixed; only its telling is kept beside
 * state.json.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class IntakeHistory {

  private final StateService stateService;
  private final FinishedTasks finished;
  private final Notifications notifications;
  private final MarkerPaths markers;
  private static final String PAUSE = "";

  private final Set<String> told = ConcurrentHashMap.newKeySet();
  private final AtomicBoolean loaded = new AtomicBoolean();

  public Set<String> held() {
    Set<String> keys = new HashSet<>(stateService.tasks().keySet());
    finished.all().stream().map(task -> task.identity().id()).forEach(keys::add);
    return keys;
  }

  /** Said once per key: a human reads it, and a second copy every poll is not a second fact. */
  public void turnAway(String key, String cause) {
    if (!firstTelling(key)) {
      return;
    }
    log.atWarn()
        .setMessage("intake turned an item away")
        .addKeyValue("ref", key)
        .addKeyValue("cause", cause)
        .log();
    notifications.send(
        Notification.housekeeping(
            Point.HOUSEKEEPING.id(),
            "intake cannot start " + key,
            cause + " — start it with the board's `do " + key + " <project>`"));
  }

  /**
   * Said once per key, with its kind. The notice names the pattern or the attachment type that
   * refused the ticket, never the text that matched.
   */
  public void refuse(String key, TicketScreen.Refusal refusal) {
    if (!firstTelling(key)) {
      return;
    }
    log.atWarn()
        .setMessage("intake refused an item")
        .addKeyValue("ref", key)
        .addKeyValue("kind", refusal.kind().id())
        .addKeyValue("value", refusal.detail())
        .addKeyValue("effect", "ticket untouched")
        .log();
    notifications.send(
        Notification.housekeeping(
            Point.HOUSEKEEPING.id(), "intake refused " + key, refusal.reason()));
  }

  /** Said once per pause: the poll after it reads fewer tasks than {@code max} ends the pause. */
  public void pauseOn(long yours, int max) {
    if (!told.add(PAUSE)) {
      return;
    }
    log.atInfo()
        .setMessage("intake paused on the human's reviews")
        .addKeyValue("yours", yours)
        .addKeyValue("max", max)
        .log();
    notifications.send(
        Notification.housekeeping(
            Point.HOUSEKEEPING.id(),
            "intake waits on your reviews",
            yours + " open tasks wait on you; intake starts none until fewer than " + max));
  }

  public void pauseOff() {
    told.remove(PAUSE);
  }

  private boolean firstTelling(String key) {
    if (loaded.compareAndSet(false, true)) {
      told.addAll(kept());
    }
    if (!told.add(key)) {
      return false;
    }
    keep(key);
    return true;
  }

  private List<String> kept() {
    try {
      return Files.isRegularFile(markers.intakeTurnedAway())
          ? ReadBounds.recordLines(markers.intakeTurnedAway())
          : List.of();
    } catch (IOException e) {
      log.atWarn()
          .setMessage("intake turned-away keys unread")
          .addKeyValue("file", markers.intakeTurnedAway())
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "they are told again")
          .log();
      return List.of();
    }
  }

  private void keep(String key) {
    try {
      Files.writeString(
          markers.intakeTurnedAway(),
          key + "\n",
          StandardOpenOption.CREATE,
          StandardOpenOption.APPEND);
    } catch (IOException e) {
      log.atWarn()
          .setMessage("intake turned-away keys not kept")
          .addKeyValue("file", markers.intakeTurnedAway())
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "a restart tells them again")
          .log();
    }
  }
}
