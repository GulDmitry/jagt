package dev.jagt.orchestrator.startup;

import dev.jagt.orchestrator.port.TrackerWorkflow;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.StartupCheck;
import dev.jagt.orchestrator.service.ConfigFile.TrackerConfig;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.TrackerEventConfig;
import dev.jagt.orchestrator.task.launch.TrackerMode;
import dev.jagt.orchestrator.task.ticket.TrackerEvent;
import dev.jagt.orchestrator.task.ticket.TrackerEventWrite;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Either end the tracker drives runs with nobody watching, so a half-written one is refused rather
 * than left to poll for a stage it can never recognise. Every stage name is the install's own: a
 * blank one matches nothing, and jagt guessing one would start work nobody asked for.
 */
@Component
@RequiredArgsConstructor
public class TrackerCheck implements StartupCheck {

  private static final String DONE_MODE_KEY = "orchestrator.tracker.events.done.mode";

  private final ConfigService configService;
  private final TrackerWorkflow workflow;

  @Override
  public List<Problem> problems() {
    TrackerConfig tracker = configService.load().tracker();
    if (TrackerMode.of(tracker.mode()).isEmpty()) {
      return List.of(
          new Problem(
              "orchestrator.tracker.mode",
              "orchestrator.tracker.mode: '"
                  + tracker.mode()
                  + "' is not one of "
                  + TrackerMode.ids()));
    }
    List<Problem> problems = new ArrayList<>(events(tracker));
    if (tracker.modeOrOff() == TrackerMode.OFF) {
      return List.copyOf(problems);
    }
    tracker
        .missing()
        .forEach(key ->
            problems.add(
                new Problem(
                    "orchestrator.tracker." + key,
                    "orchestrator.tracker."
                        + key
                        + ": mode is '"
                        + tracker.modeOrOff().id()
                        + "' and this is blank,"
                        + " so that end would never recognise anything")));
    if ("none".equals(workflow.id()) && !tracker.missing().contains("workflow")) {
      problems.add(
          new Problem(
              "orchestrator.tracker.workflow",
              "orchestrator.tracker.workflow: '"
                  + tracker.workflow()
                  + "' is not a workflow jagt carries, so nothing reads your tracker — see"
                  + " docs/configuration/reads-roles-tracker.md for the ones it does"));
    }
    return List.copyOf(problems);
  }

  private static List<Problem> events(TrackerConfig tracker) {
    List<Problem> problems = new ArrayList<>();
    Optional.ofNullable(tracker.events()).map(Map::keySet).orElse(Set.of()).stream()
        .filter(name -> !TrackerEvent.ids().contains(name))
        .forEach(name ->
            problems.add(
                new Problem(
                    "orchestrator.tracker.events." + name,
                    "orchestrator.tracker.events."
                        + name
                        + ": not one of "
                        + TrackerEvent.ids()
                        + ", so it would never write")));
    if (TrackerEventConfig.of(tracker, TrackerEvent.DONE)
        .filter(done -> done.mode() == TrackerEventWrite.Mode.DRAFT)
        .isPresent()) {
      problems.add(
          new Problem(
              DONE_MODE_KEY,
              DONE_MODE_KEY
                  + ": a done task is dropped, so no draft can wait on it; set post or remove the"
                  + " event"));
    }
    return problems;
  }
}
