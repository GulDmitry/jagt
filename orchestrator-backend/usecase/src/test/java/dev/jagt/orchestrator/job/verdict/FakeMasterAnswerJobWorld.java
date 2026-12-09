package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.verdict.TestMasterAnswerJobBuilder.masterAnswerJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.PanelAnswer;
import java.nio.file.Path;
import lombok.Getter;

@Getter
public final class FakeMasterAnswerJobWorld {

  private final ConfigService config = mock(ConfigService.class);
  private final PanelAnswer panel = mock(PanelAnswer.class);
  private final MasterAnswers answers = mock(MasterAnswers.class);
  private final StateService state;
  private final MasterAnswerJob job;

  public FakeMasterAnswerJobWorld(Path root) {
    state = stateService().withRoot(root).build();
    when(config.load()).thenReturn(masterAnswerJob().config());
    job = masterAnswerJob().build(state, config, panel, answers);
  }

  public String unansweredOf(String taskId) {
    return state.task(taskId).orElseThrow().work().arbiterOrNone().unanswered();
  }
}
