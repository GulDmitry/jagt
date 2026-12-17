package dev.jagt.orchestrator.capability.ship;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Path;
import java.util.List;
import org.mockito.ArgumentCaptor;

record ShipTasksModel(StateService state, StepRelay relay) {

  void holdsTwoRepositories(String title) {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
            .repos(
                List.of(
                    TaskRepo.of("demo", "/wt").withRemoteUrl("git@host:demo/demo.git"),
                    TaskRepo.of("web", "/wt-web").withRemoteUrl("git@host:demo/web.git")))
            .ticket(tb -> tb.title(title))
            .build());
  }

  void holdsTwoRequestsFrom(Path worktree) {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("demo", worktree.toString(), TaskStatus.REVIEW_PENDING)
            .repos(
                List.of(
                    new TaskRepo("demo", worktree.toString(), null, "http://mr/1"),
                    new TaskRepo("web", "/wt-web", null, "http://mr/2")))
            .build());
  }

  String instructionShipped() {
    ArgumentCaptor<String> instruction = ArgumentCaptor.captor();
    verify(relay)
        .write(eq("ABC-42"), eq(Step.SHIP), instruction.capture(), any(SessionStanding.class));
    return instruction.getValue();
  }
}
