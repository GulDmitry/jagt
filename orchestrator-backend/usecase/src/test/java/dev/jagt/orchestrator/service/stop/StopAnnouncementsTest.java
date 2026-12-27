package dev.jagt.orchestrator.service.stop;

import static dev.jagt.orchestrator.service.repo.TestRequestLabelsConfigBuilder.requestLabelsConfig;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.journal.StopLog;
import dev.jagt.orchestrator.service.repo.RequestLabelling;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

@Tag("scenario:git/the-three-events")
class StopAnnouncementsTest {

  @TempDir private Path root;

  @Test
  void labelsTheRequestOfTaskThatStopped() {
    CodeHost host = mock(CodeHost.class, _ -> Answer.unavailable());
    StopAnnouncements announcements =
        new StopAnnouncements(
            new StopLog(
                new JsonMapper(),
                new OrchestratorPaths(
                        OrchestratorProperties.defaults()
                            .withRoot(root.toString())
                            .withData(root.toString()),
                        FakeHost.machine())
                    .recordPaths()),
            new RequestLabelling(
                host,
                requestLabelsConfig()
                    .withLabels(Map.of("stopped.ships", List.of("stop:ships")))
                    .build()));
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEWED)
            .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
            .build();

    announcements.announce("ABC-42", task, new TaskStop(TaskStop.Trigger.SHIPS, 1L, "evidence"));

    verify(host).labelRequest("proj", "http://mr/1", List.of("stop:ships"));
  }
}
