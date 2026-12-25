package dev.jagt.orchestrator.job.fault;

import dev.jagt.orchestrator.capability.deploy.DeployService;
import dev.jagt.orchestrator.capability.done.BriefStamps;
import dev.jagt.orchestrator.capability.done.FinishedArtifacts;
import dev.jagt.orchestrator.capability.done.TaskRetirement;
import dev.jagt.orchestrator.capability.ship.ShipService;
import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.service.review.ReviewSweepService;
import dev.jagt.orchestrator.service.task.ArchivedTaskFolder;
import dev.jagt.orchestrator.service.task.FinishedTasks;
import java.util.stream.Stream;
import lombok.Getter;
import org.mockito.Mockito;

@Getter
final class FaultCapabilitiesModel {

  private final ShipService ships = FaultUnscriptedModel.port(ShipService.class, "ship");
  private final DeployService deploys = FaultUnscriptedModel.port(DeployService.class, "deploy");
  private final TaskRetirement retirement =
      FaultUnscriptedModel.port(TaskRetirement.class, "retirement");
  private final FinishedTasks finished =
      FaultUnscriptedModel.port(FinishedTasks.class, "finished tasks");
  private final FinishedArtifacts artifacts =
      FaultUnscriptedModel.port(FinishedArtifacts.class, "artifacts");
  private final ArchivedTaskFolder folders =
      FaultUnscriptedModel.port(ArchivedTaskFolder.class, "folders");
  private final BriefStamps stamps = FaultUnscriptedModel.port(BriefStamps.class, "stamps");
  private final ReviewSweepService sweep =
      FaultUnscriptedModel.port(ReviewSweepService.class, "review sweep");
  private final Notifications notifications =
      FaultUnscriptedModel.port(Notifications.class, "notifications");

  void close() {
    Stream.of(
            ships, deploys, retirement, finished, artifacts, folders, stamps, sweep, notifications)
        .forEach(Mockito.framework()::clearInlineMock);
  }
}
