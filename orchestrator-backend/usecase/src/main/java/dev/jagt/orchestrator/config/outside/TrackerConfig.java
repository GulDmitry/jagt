package dev.jagt.orchestrator.config.outside;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import dev.jagt.orchestrator.task.launch.TrackerMode;
import dev.jagt.orchestrator.task.ticket.TicketScreen;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.AccessLevel;
import lombok.With;
import org.jspecify.annotations.Nullable;

/**
 * The two ends the tracker drives: work arriving unasked, and a task closing on the stage that says
 * it landed. {@code workflow} names the vocabulary those stages are read in and is bound at
 * STARTUP, unlike everything beside it. Nothing carries a default stage name: no two installs spell
 * their workflow alike, and a guessed one starts work nobody asked for.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@With
public record TrackerConfig(
    @Nullable String mode,
    @Nullable String workflow,
    @Nullable String assignee,
    @Nullable String startStatus,
    @Nullable String doneStatus,
    @Nullable Integer everyMinutes,
    @Nullable List<String> projects,
    @Nullable String file,
    @With(AccessLevel.NONE) @Nullable String criteriaField,
    @With(AccessLevel.NONE) @Nullable Intake intake,
    @With(AccessLevel.NONE) @Nullable String mcpServer,
    @With(AccessLevel.NONE) @Nullable Screen screen,
    @With(AccessLevel.NONE) @Nullable Map<String, Event> events) {

  private static final String FILE_WORKFLOW = "file";

  public TrackerConfig(
      @Nullable String mode,
      @Nullable String workflow,
      @Nullable String assignee,
      @Nullable String startStatus,
      @Nullable String doneStatus,
      @Nullable Integer everyMinutes) {
    this(
        mode,
        workflow,
        assignee,
        startStatus,
        doneStatus,
        everyMinutes,
        null,
        null,
        null,
        null,
        null,
        null,
        null);
  }

  /** What a ticket may not hold for intake to take it; screens nothing where unset. */
  public TicketScreen screenOrEmpty() {
    return screen == null
        ? TicketScreen.defaults()
        : new TicketScreen(screen.patterns(), screen.attachmentTypes());
  }

  /** Blank where no server is named. */
  public String mcpServerOrBlank() {
    return mcpServer == null ? "" : mcpServer.strip();
  }

  public static TrackerConfig defaults() {
    return new TrackerConfig(null, null, null, null, null, null);
  }

  /** The tracker projects work is taken from; empty takes from every one. */
  public List<String> projectsOrAll() {
    return projects == null
        ? List.of()
        : projects.stream().filter(p -> p != null && !p.isBlank()).map(String::strip).toList();
  }

  /** Blank where acceptance criteria sit in no field of their own. */
  public String criteriaFieldOrBlank() {
    return criteriaField == null ? "" : criteriaField.strip();
  }

  public TrackerMode modeOrOff() {
    return TrackerMode.of(mode).orElse(TrackerMode.OFF);
  }

  public int everyMinutesOrDefault() {
    return everyMinutes == null ? 10 : everyMinutes;
  }

  /** Null where intake is not capped by the human's reviews. */
  public @Nullable Integer maxYours() {
    return intake == null ? null : intake.maxYours();
  }

  /**
   * The keys this mode needs and nobody filled in, so a startup check names them all at once rather
   * than one per restart. A stage only one end reads is asked for only where that end is on.
   */
  public List<String> missing() {
    TrackerMode running = modeOrOff();
    boolean fileTracker = FILE_WORKFLOW.equals(workflow);
    return Stream.of(
            needs("workflow", workflow, true),
            needs("assignee", assignee, running.takes() && !fileTracker),
            needs("startStatus", startStatus, running.takes()),
            needs("doneStatus", doneStatus, running.closes()),
            needs("file", file, fileTracker && running != TrackerMode.OFF))
        .flatMap(Optional::stream)
        .toList();
  }

  private static Optional<String> needs(String key, @Nullable String value, boolean wanted) {
    return wanted && blank(value) ? Optional.of(key) : Optional.empty();
  }

  private static boolean blank(@Nullable String value) {
    return value == null || value.isBlank();
  }

  /** {@code maxYours}: the open tasks waiting on the human past which intake starts none. */
  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Intake(@Nullable Integer maxYours) {}

  /** One event's write: the status to move to, the comment to add, and {@code draft|post}. */
  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Event(
      @Nullable String transition, @Nullable String comment, @Nullable String mode) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Screen(
      @Nullable List<String> refusePatterns,
      @JsonProperty("allowedAttachmentTypes") @Nullable List<String> allowedTypes) {

    List<String> patterns() {
      return refusePatterns == null ? List.of() : refusePatterns;
    }

    List<String> attachmentTypes() {
      return allowedTypes == null ? List.of() : allowedTypes;
    }
  }
}
