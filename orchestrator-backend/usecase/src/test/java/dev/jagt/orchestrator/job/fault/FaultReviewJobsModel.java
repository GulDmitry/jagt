package dev.jagt.orchestrator.job.fault;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.codereview.BotAnswerJob;
import dev.jagt.orchestrator.job.codereview.BotAnswers;
import dev.jagt.orchestrator.job.codereview.CodeReviewJob;
import dev.jagt.orchestrator.job.codereview.CodeReviewPanel;
import dev.jagt.orchestrator.job.codereview.CodeReviewRound;
import dev.jagt.orchestrator.job.codereview.PreShipReview;
import dev.jagt.orchestrator.job.codereview.request.ReviewLedger;
import dev.jagt.orchestrator.job.codereview.request.ReviewSubjects;
import dev.jagt.orchestrator.job.codereview.signals.ReviewResolutions;
import dev.jagt.orchestrator.job.codereview.signals.ReviewSignalsJob;
import dev.jagt.orchestrator.job.codereview.signals.ReviewStats;
import dev.jagt.orchestrator.job.codereview.signals.TestReviewSignalsJobBuilder;
import dev.jagt.orchestrator.job.codereview.signals.TestSignalRecorderBuilder;
import dev.jagt.orchestrator.service.CodeReviewSettings;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import dev.jagt.orchestrator.testing.FakeRequestNotes;
import java.util.List;
import java.util.stream.Stream;
import org.mockito.Mockito;

/** The jobs that review a code host's requests, over collaborators no schedule scripts. */
final class FaultReviewJobsModel {

  private final CodeReviewSettings settings =
      FaultUnscriptedModel.port(CodeReviewSettings.class, "review settings");
  private final ReviewSubjects subjects =
      FaultUnscriptedModel.port(ReviewSubjects.class, "review subjects");
  private final BotAnswers botAnswers = FaultUnscriptedModel.port(BotAnswers.class, "bot answers");
  private final CodeReviewRound round = FaultUnscriptedModel.port(CodeReviewRound.class, "round");
  private final PreShipReview preShip = FaultUnscriptedModel.port(PreShipReview.class, "pre-ship");
  private final ReviewLedger ledger = FaultUnscriptedModel.port(ReviewLedger.class, "ledger");
  private final ReviewStats stats = FaultUnscriptedModel.port(ReviewStats.class, "stats");
  private final CodeReviewPanel panel = FaultUnscriptedModel.port(CodeReviewPanel.class, "panel");
  private final ReviewResolutions resolutions =
      FaultUnscriptedModel.port(ReviewResolutions.class, "resolutions");

  List<BackgroundJob> build(ConfigService config) {
    ReviewSignalsJob signals =
        TestReviewSignalsJobBuilder.reviewSignalsJob()
            .build(
                ledger,
                subjects,
                new FakeRequestNotes(),
                TestSignalRecorderBuilder.signalRecorder().build(stats, panel, resolutions),
                new FakeJobFaults());
    return List.of(
        new BotAnswerJob(settings, subjects, botAnswers, config),
        new CodeReviewJob(settings, subjects, round, config, preShip),
        signals);
  }

  void close() {
    Stream.of(settings, subjects, botAnswers, round, preShip, ledger, stats, panel, resolutions)
        .forEach(Mockito.framework()::clearInlineMock);
  }
}
