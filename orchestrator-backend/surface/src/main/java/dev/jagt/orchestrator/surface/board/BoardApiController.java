package dev.jagt.orchestrator.surface.board;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import dev.jagt.orchestrator.command.CommandReference;
import dev.jagt.orchestrator.command.GlobalCommand;
import dev.jagt.orchestrator.command.GlobalCommands;
import dev.jagt.orchestrator.flow.view.Phase;
import dev.jagt.orchestrator.flow.view.TaskView;
import dev.jagt.orchestrator.job.scheduler.JobScheduler;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.role.HeaderChips.HeaderChip;
import dev.jagt.orchestrator.service.task.TaskViews;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class BoardApiController {

  private final TaskViews taskViews;
  private final TaskEventStream events;
  private final GlobalCommands globals;
  private final HeaderState header;

  @GetMapping("/tasks")
  public Board tasks() {
    var snapshot = taskViews.snapshot();
    return new Board(
        snapshot.tasks(),
        snapshot.projects(),
        offers(snapshot.tasks()),
        new Board.Cadence(snapshot.cadence().summary(), snapshot.cadence().enabled()),
        new Board.Header(header.summary(), header.chips(), header.reachLost(), header.roleLogs()),
        new Board.Choices(BranchStrategy.choices(), Phase.choices()));
  }

  private Map<String, List<String>> offers(List<TaskView> tasks) {
    Map<String, List<String>> offers = new LinkedHashMap<>();
    for (TaskView task : tasks) {
      List<String> ids =
          globals.all().stream()
              .filter(command -> command.offeredOn(task))
              .map(GlobalCommand::id)
              .toList();
      if (!ids.isEmpty()) {
        offers.put(task.id(), ids);
      }
    }
    return offers;
  }

  @GetMapping("/jobs")
  public List<JobScheduler.Status> jobs() {
    return header.statuses();
  }

  @GetMapping("/commands")
  public List<CommandReference.Verb> commands() {
    return CommandReference.verbs(globals.all());
  }

  /**
   * Reports only: a GET must not start work. {@code about} is what a typed line puts after the
   * verb.
   */
  @GetMapping(value = "/commands/{id}", produces = MediaType.TEXT_PLAIN_VALUE)
  public String report(
      @PathVariable String id, @RequestParam(required = false) @Nullable String about) {
    return globals
        .byId(id)
        .filter(GlobalCommand::report)
        .orElseThrow(() -> new IllegalArgumentException("No report '" + id + "'"))
        .run(about == null ? "" : about);
  }

  @PostMapping("/commands/{id}")
  public Ran execute(
      @PathVariable String id,
      @RequestParam(required = false) @Nullable String about,
      @RequestBody(required = false) @Nullable String body) {
    return new Ran(
        globals
            .byId(id)
            .filter(command -> !command.report() || !(body == null || body.isBlank()))
            .orElseThrow(() -> new IllegalArgumentException("No command '" + id + "' to run"))
            .run(about == null ? "" : about, body == null ? "" : body));
  }

  @GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  public SseEmitter events() {
    return events.open();
  }

  public record Board(
      List<TaskView> tasks,
      List<String> projects,
      Map<String, List<String>> offers,
      @JsonUnwrapped Cadence cadence,
      @JsonUnwrapped Header header,
      @JsonUnwrapped Choices choices) {

    public record Cadence(String autoReview, boolean autoReviewEnabled) {}

    public record Header(
        JobScheduler.Summary jobs,
        List<HeaderChip> chips,
        List<ReachLost> reach,
        List<String> roleLogs) {}

    public record Choices(
        List<BranchStrategy.Choice> branchStrategies, List<Phase.Choice> phases) {}
  }

  public record Ran(String message) {}
}
