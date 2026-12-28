package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.config.session.AgentConfig;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.service.launch.StartGate;
import dev.jagt.orchestrator.service.worktree.FileIo;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.plan.Artifact;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.session.Session.StartRung;
import dev.jagt.orchestrator.task.usage.ModelTier;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SessionLaunch {

  private final ConfigService configService;
  private final StateService stateService;
  private final AgentRuntime runtime;
  private final StartGate gate;
  private final RungProvisioning provisioning;

  Rung prepare(String taskId, Path worktreePath, @Nullable ModelTier at) {
    Optional<TaskState> task = stateService.task(taskId);
    Optional<String> blocked = gate.blocked(task);
    if (blocked.isPresent()) {
      throw Refusal.byState("no session starts: " + blocked.get());
    }
    ConfigFile config = configService.load();
    List<Rung> rungs = config.agent().tiersFor(runtime);
    Rung first = rungs.isEmpty() ? Rung.none() : rungs.getFirst();
    Optional<String> noted = notedModel(worktreePath, config);
    String own = noted.orElse(first.model());
    List<String> labels = rungs.stream().map(rung -> rung.label(first.cli())).toList();
    int start = startRung(config.agent(), rungs, noted, task);
    ModelTier tier =
        at == null ? ModelTier.above(labels.isEmpty() ? own : labels.get(start), labels) : at;
    Rung rung =
        rungs.isEmpty()
            ? first.withModel(own)
            : at == null
                ? rungs.get(start).withModel(noted.orElse(rungs.get(start).model()))
                : rungs.get(liftedRung(at, rungs.size()));
    String cli = rung.cli().isEmpty() ? null : rung.cli();
    StartRung startedOn = startedOn(rungs, rung, start, at);
    stateService.reduce(
        taskId,
        (reducer, state) ->
            reducer
                .turns()
                .sessionStartedOver(state)
                .withWork(w -> w.withTier(tier).withCli(cli).withFirstRung(startedOn)));
    provisioning.provide(rung, worktrees(worktreePath, task));
    return rung;
  }

  /** The session's worktree first, then every other repository's of the task. */
  private List<Path> worktrees(Path session, Optional<TaskState> task) {
    return Stream.concat(
            Stream.of(session),
            task.stream()
                .flatMap(state -> state.repos().stream())
                .map(TaskRepo::worktreePath)
                .filter(Objects::nonNull)
                .map(Path::of))
        .distinct()
        .toList();
  }

  /** The rung whose model the notes name, else the one its type routes to, else the first. */
  private static int startRung(
      AgentConfig agent, List<Rung> rungs, Optional<String> noted, Optional<TaskState> task) {
    if (rungs.isEmpty()) {
      return 0;
    }
    if (noted.isPresent()) {
      return IntStream.range(0, rungs.size())
          .filter(n -> rungs.get(n).model().equals(noted.get()))
          .findFirst()
          .orElse(0);
    }
    return agent.startRungFor(
        task.map(state -> state.ticket().trackerType()).orElse(null), rungs.size());
  }

  /** The rung the session runs on, by its index in the ladder; null where the ladder is empty. */
  private static @Nullable StartRung startedOn(
      List<Rung> rungs, Rung rung, int start, @Nullable ModelTier at) {
    if (rungs.isEmpty()) {
      return null;
    }
    return new StartRung(at == null ? start : liftedRung(at, rungs.size()), rung.model());
  }

  /** A tier counts from its start rung to the top of the ladder it was cut from. */
  private static int liftedRung(ModelTier tier, int rungs) {
    return Math.max(0, rungs - tier.rungs().size() + tier.rung());
  }

  private Optional<String> notedModel(Path worktree, ConfigFile config) {
    List<String> models = config.agent().modelsFor(runtime);
    return FileIo.read(worktree.resolve(Artifact.NOTES.fileName()))
        .flatMap(TaskNotes::nextModel)
        .filter(models::contains);
  }
}
