package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.service.reach.SessionVet;
import dev.jagt.orchestrator.service.worktree.FileIo;
import dev.jagt.orchestrator.task.plan.Artifact;
import dev.jagt.orchestrator.task.usage.ModelTier;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SessionLaunch {

  private final ConfigService configService;
  private final StateService stateService;
  private final AgentRuntime runtime;
  private final SessionVet credentials;

  String prepare(String taskId, Path worktreePath, @Nullable ModelTier at) {
    String failing = stateService.task(taskId).map(credentials::vet).orElse(null);
    if (failing != null) {
      throw Refusal.byState("no session starts: " + failing);
    }
    ConfigFile config = configService.load();
    String own = modelFor(worktreePath, config);
    ModelTier tier = at == null ? ModelTier.above(own, config.agent().tiersFor(runtime)) : at;
    stateService.reduce(
        taskId,
        (reducer, task) ->
            reducer.turns().sessionStartedOver(task).withWork(w -> w.withTier(tier)));
    return tier == null ? own : tier.current();
  }

  private String modelFor(Path worktree, ConfigFile config) {
    List<String> models = config.agent().modelsFor(runtime);
    return FileIo.read(worktree.resolve(Artifact.NOTES.fileName()))
        .flatMap(TaskNotes::nextModel)
        .or(() -> Optional.of(config.agent().modelOrInherited()))
        .filter(models::contains)
        .orElse("");
  }
}
