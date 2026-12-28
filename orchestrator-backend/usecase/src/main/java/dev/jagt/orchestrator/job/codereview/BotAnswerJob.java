package dev.jagt.orchestrator.job.codereview;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.codereview.request.ReviewSubjects;
import dev.jagt.orchestrator.service.CodeReviewSettings;
import dev.jagt.orchestrator.service.CodeReviewSettings.Settings;
import dev.jagt.orchestrator.service.ConfigService;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Answers a review bot on a request no task holds, where notes are on. */
@Service
@RequiredArgsConstructor
public class BotAnswerJob implements BackgroundJob {

  private final CodeReviewSettings settings;
  private final ReviewSubjects subjects;
  private final BotAnswers answers;
  private final ConfigService configService;

  @Override
  public String id() {
    return "bot-answer";
  }

  @Override
  public Serves serves() {
    return Serves.TASKS;
  }

  @Override
  public String describe() {
    return "answer each review bot's note once, at most three times per thread";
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
    return JobOutcome.settled(
        subjects.list().subjects().stream()
            .filter(subject -> !subject.own() && read.postOthers())
            .map(subject -> answers.answer(subject, read, model))
            .toList());
  }
}
