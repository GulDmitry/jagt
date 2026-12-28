package dev.jagt.orchestrator.job.codereview;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.codereview.request.ReviewSubjects;
import dev.jagt.orchestrator.service.CodeReviewSettings;
import dev.jagt.orchestrator.service.CodeReviewSettings.Settings;
import dev.jagt.orchestrator.service.ConfigService;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Reads the change of a task before its ship, the requests jagt's own tasks hold and those the host
 * names for review.
 */
@Service
@RequiredArgsConstructor
public class CodeReviewJob implements BackgroundJob {

  private final CodeReviewSettings settings;
  private final ReviewSubjects subjects;
  private final CodeReviewRound round;
  private final ConfigService configService;
  private final PreShipReview preShip;

  @Override
  public String id() {
    return "code-review";
  }

  @Override
  public Serves serves() {
    return Serves.TASKS;
  }

  @Override
  public String describe() {
    return "read each request's change once per new head and note what a reviewer would";
  }

  @Override
  public Duration every() {
    return Duration.ofMinutes(1);
  }

  @Override
  public JobOutcome run() {
    Settings read = settings.load();
    if (!read.enabled()) {
      return JobOutcome.skipped("the code reviewer is off");
    }
    String model = configService.load().role(CodeReviewSettings.ROLE).modelOrInherited();
    List<JobOutcome> outcomes = new ArrayList<>();
    outcomes.add(preShip.run(model, read));
    subjects.list().subjects().forEach(subject -> outcomes.add(round.run(subject, read, model)));
    return JobOutcome.settled(outcomes);
  }
}
