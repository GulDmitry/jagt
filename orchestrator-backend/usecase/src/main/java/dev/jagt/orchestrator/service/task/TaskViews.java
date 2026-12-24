package dev.jagt.orchestrator.service.task;

import dev.jagt.orchestrator.config.source.ConfigSource;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.view.Owner;
import dev.jagt.orchestrator.flow.view.TaskView;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.log.ReadBounds;
import dev.jagt.orchestrator.service.review.AutoReviewCadence;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Builds the ONE projection a human surface renders, in the order the tasks were REGISTERED: an
 * alias is reused the moment it is freed, so ordering by one drops a new task into the gap a
 * retired one left. Which order a surface shows is then the surface's own answer.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TaskViews {

  static final int MAX_TITLE = 200;
  static final int MAX_MESSAGE = 500;

  private final StateService stateService;
  private final ConfigService configService;
  private final LiveReads live;
  private final Clock clock;
  private final FlowRules rules;

  /** The board's push: each task whose agent works carries its last screen line. */
  public Snapshot snapshot() {
    Snapshot plain = snapshot(stateService.tasks());
    List<TaskView> views =
        plain.tasks().stream()
            .map(view ->
                view.owner() == Owner.AGENT
                    ? view.withActivity(live.lastLine(view.id()).orElse(null))
                    : view)
            .toList();
    return new Snapshot(views, plain.cadence(), plain.projects());
  }

  private Snapshot snapshot(Map<String, TaskState> tasks) {
    ConfigFile config = readableConfig();
    AutoReviewCadence cadence = AutoReviewCadence.from(config.autoReview());
    long now = clock.millis();
    Map<String, String> deployBranches = new java.util.LinkedHashMap<>();
    config.projects().forEach((key, project) -> deployBranches.put(key, project.deployBranch()));
    List<TaskView> views =
        tasks.entrySet().stream()
            .map(entry -> viewOf(entry, config, cadence, now, deployBranches))
            .toList();
    return new Snapshot(views, cadence, List.copyOf(config.projects().keySet()));
  }

  private TaskView viewOf(
      Map.Entry<String, TaskState> entry,
      ConfigFile config,
      AutoReviewCadence cadence,
      long now,
      Map<String, String> deployBranches) {
    String id = entry.getKey();
    TaskState task = entry.getValue();
    Duration cacheLifetime = config.agent().cacheLifetimeOrDefault();
    return TaskView.of(
            rules, id, task, live.round(task, config), cadence.watch(task, now), deployBranches)
        .withKept(config.arbiter().profile().keptOn(task))
        .withRoleResults(live.roleResults(id, task))
        .showingColdAt(live.coldAt(task, cacheLifetime))
        .withChoices(QuestionNotes.of(task));
  }

  public List<TaskView> all() {
    return snapshot(stateService.tasks()).tasks();
  }

  /** A task per line, without its history or spend. */
  public String listing() {
    Map<String, TaskState> tasks = stateService.tasks();
    String listing =
        snapshot(tasks).tasks().stream()
            .map(view -> listed(tasks.get(view.id()), view))
            .collect(Collectors.joining("\n"));
    return listing.isEmpty() ? "no tasks" : listing;
  }

  private String listed(@Nullable TaskState task, TaskView view) {
    String tail = Optional.ofNullable(task).map(TaskViews::tailOf).orElse("");
    return view.id()
        + " ["
        + view.status()
        + "]"
        + tail
        + " alias="
        + (view.alias() == null ? "-" : view.alias())
        + " legal="
        + view.actions().stream().map(TaskView.ActionView::id).collect(Collectors.joining(","));
  }

  private static String tailOf(TaskState t) {
    return (t.ticket().title() == null
            ? ""
            : " " + ReadBounds.oldest(t.ticket().title(), MAX_TITLE))
        + (t.standing().message() == null || t.standing().message().isBlank()
            ? ""
            : " — " + ReadBounds.oldest(t.standing().message(), MAX_MESSAGE))
        + (t.standing().report() == AgentReport.PLAIN
            ? ""
            : " report=" + t.standing().report().name().toLowerCase(Locale.ROOT))
        + t.repos().stream()
            .map(repo ->
                " | " + repo.worktreePath() + (repo.mrUrl() == null ? "" : " " + repo.mrUrl()))
            .collect(Collectors.joining());
  }

  /**
   * The configuration, or its defaults when the file cannot be read: {@code jagt.yml} is
   * hand-edited while jagt runs, and a half-saved file would throw out of a render loop. The
   * failure is logged, never swallowed.
   */
  private ConfigFile readableConfig() {
    try {
      return configService.load();
    } catch (ConfigSource.Unreadable e) {
      log.atWarn()
          .setMessage("config read failed")
          .addKeyValue("scope", "render")
          .addKeyValue("cause", e.toString())
          .log();
      return ConfigFile.defaults();
    }
  }

  /**
   * One render's worth of answers, read from the configuration ONCE so two reads cannot disagree
   * mid-render.
   */
  public record Snapshot(List<TaskView> tasks, AutoReviewCadence cadence, List<String> projects) {}
}
