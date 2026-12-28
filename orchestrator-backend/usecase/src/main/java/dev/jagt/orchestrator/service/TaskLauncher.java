package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.service.launch.StartGate;
import dev.jagt.orchestrator.service.launch.TaskLaunches;
import dev.jagt.orchestrator.service.launch.pending.PendingStarts;
import dev.jagt.orchestrator.task.launch.LaunchRequest;
import dev.jagt.orchestrator.task.launch.Launched;
import dev.jagt.orchestrator.task.launch.PendingStart;
import dev.jagt.orchestrator.task.launch.PendingStart.Placement;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.observe.Writing;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * The one place a task is started. It owns the decisions launching needs and nothing about how the
 * request arrived.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TaskLauncher {

  private static final int ONE_PROJECT = 1;

  private final ConfigService configService;
  private final TaskLaunches launches;
  private final TaskResume resumes;
  private final PendingStarts pending;
  private final StartGate gate;

  /**
   * Spins up a task for {@code ref}, an issue key or a URL to it in any tracker, or for the words a
   * line opening on a project key carries instead. Throws {@link IllegalArgumentException} when the
   * request itself is unusable. NO TASK NAMING AN ITEM IS CREATED WITHOUT THAT ITEM'S OWN FACTS: a
   * later read cannot tell an item that has no link from one that was never reached.
   */
  public Launched launchLine(String line) {
    return launch(LaunchRequest.ofLine(line, configService.load().projects().keySet()));
  }

  public Launched launch(LaunchRequest request) {
    return recorded(
        pending.keyFor(request), request, Placement.PLACED, () -> start(request, Placement.PLACED));
  }

  /** {@code read} is the item's facts already read and paid for, as intake reads them. */
  public Launched launch(LaunchRequest request, Billed<TicketFacts> read) {
    return recorded(
        pending.keyFor(request),
        request,
        Placement.PLACED,
        () ->
            launches.ticket(
                request,
                request.project() != null ? resolveProjects(request.project()) : null,
                read));
  }

  /**
   * Runs an interrupted or a waiting start again from its saved request; the record keeps its key,
   * so the start is replaced, never doubled.
   */
  public Launched resumeStart(String key) {
    PendingStart saved =
        pending
            .find(key)
            .orElseThrow(() -> new IllegalArgumentException("no interrupted start " + key));
    return recorded(
        key, saved.request(), saved.placement(), () -> start(saved.request(), saved.placement()));
  }

  private Launched recorded(
      String key, LaunchRequest request, Placement placement, Supplier<Launched> start) {
    Optional<String> shortage = gate.shortage();
    if (shortage.isPresent()) {
      pending.waits(key, request, placement, shortage.get());
      return Launched.refused(
          Launched.Reason.WAITING,
          key + " " + shortage.get() + "; it starts by itself when the memory has room");
    }
    pending.begin(key, request, placement);
    try {
      return start.get();
    } finally {
      if (pending.end(key) instanceof Writing.Unwritten unwritten) {
        log.atWarn()
            .setMessage("pending start not ended")
            .addKeyValue("key", key)
            .addKeyValue("cause", unwritten.cause())
            .addKeyValue("effect", "the board's head keeps it for resume or discard")
            .log();
      }
    }
  }

  private Launched start(LaunchRequest request, Placement placement) {
    if (placement == Placement.UNPLACED) {
      if (AgentSessions.launchMode(request.mode()) != LaunchMode.PLAN) {
        return Launched.refused(
            "error: no project and no plan first — choose a project, or start with plan first");
      }
      return unusable(request).orElseGet(() -> launches.unplaced(request));
    }
    return unusable(request)
        .orElseGet(() ->
            request.ref() != null
                // An unknown project is settled before the read, not after paying for one.
                ? launches.ticket(
                    request, request.project() != null ? resolveProjects(request.project()) : null)
                : launches.written(request, resolveProjects(request.project())));
  }

  /**
   * A start with no project: only a plan can come before the repository is known, and no router is
   * asked.
   */
  public Launched launchUnplaced(LaunchRequest request) {
    return recorded(
        pending.keyFor(request),
        request,
        Placement.UNPLACED,
        () -> start(request, Placement.UNPLACED));
  }

  private static Optional<Launched> unusable(LaunchRequest request) {
    if (request.ref() != null && request.ref().codePoints().anyMatch(Character::isWhitespace)) {
      return Optional.of(
          Launched.refused(
              "error: a ticket is a key or a URL; for your own words pick a project"
                  + " and say what to do"));
    }
    return request.ref() == null && (request.notes() == null || request.notes().isBlank())
        ? Optional.of(
            Launched.refused(Launched.Reason.NOTHING_TO_DO, "error: no ticket and nothing to do"))
        : Optional.empty();
  }

  public Launched resume(String reviewRequestUrl) {
    return resumes.resume(reviewRequestUrl);
  }

  /**
   * In the order given, the FIRST being where the agent's session runs; or the only project
   * configured.
   */
  public List<String> resolveProjects(@Nullable String project) {
    Set<String> keys = configService.load().projects().keySet();
    if (project != null && !project.isBlank()) {
      List<String> named =
          Arrays.stream(project.split(","))
              .map(String::strip)
              .filter(key -> !key.isEmpty())
              .distinct()
              .toList();
      List<String> unknown = named.stream().filter(key -> !keys.contains(key)).toList();
      if (!unknown.isEmpty()) {
        throw new IllegalArgumentException("unknown project " + unknown + ". Configured: " + keys);
      }
      if (named.isEmpty()) {
        throw new IllegalArgumentException("no project named. Configured: " + keys);
      }
      return named;
    }
    if (keys.size() == ONE_PROJECT) {
      return List.of(keys.iterator().next());
    }
    throw new IllegalArgumentException("multiple projects " + keys + " — specify one");
  }
}
