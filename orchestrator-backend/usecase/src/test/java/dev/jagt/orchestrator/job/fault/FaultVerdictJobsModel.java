package dev.jagt.orchestrator.job.fault;

import static dev.jagt.orchestrator.job.question.TestMasterQuestionJobBuilder.masterQuestionJob;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.question.MasterQuestionJob;
import dev.jagt.orchestrator.job.verdict.MasterAnswers;
import dev.jagt.orchestrator.job.verdict.MasterReviewJob;
import dev.jagt.orchestrator.job.verdict.MasterRuling;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterPanel;
import dev.jagt.orchestrator.service.master.MasterReview;
import dev.jagt.orchestrator.service.master.PanelAnswer;
import java.util.List;
import java.util.stream.Stream;
import org.mockito.Mockito;

/** The jobs through which the Master answers and judges, over collaborators no schedule scripts. */
final class FaultVerdictJobsModel {

  private final PanelAnswer panelAnswer = FaultUnscriptedModel.port(PanelAnswer.class, "panel");
  private final MasterAnswers answers = FaultUnscriptedModel.port(MasterAnswers.class, "answers");
  private final MasterPanel panel = FaultUnscriptedModel.port(MasterPanel.class, "panel");
  private final MasterReview review = FaultUnscriptedModel.port(MasterReview.class, "review");
  private final MasterRuling ruling = FaultUnscriptedModel.port(MasterRuling.class, "ruling");

  List<BackgroundJob> build(StateService state, ConfigService config) {
    MasterQuestionJob answerJob = masterQuestionJob().build(state, config, panelAnswer, answers);
    return List.of(answerJob, new MasterReviewJob(state, config, panel, review, ruling));
  }

  void close() {
    Stream.of(panelAnswer, answers, panel, review, ruling)
        .forEach(Mockito.framework()::clearInlineMock);
  }
}
