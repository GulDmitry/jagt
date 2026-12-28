package dev.jagt.orchestrator.job.codereview;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.codereview.request.ReviewSubjects;
import dev.jagt.orchestrator.job.codereview.request.Subject;
import dev.jagt.orchestrator.service.CodeReviewSettings;
import dev.jagt.orchestrator.service.CodeReviewSettings.Settings;
import dev.jagt.orchestrator.service.ConfigService;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Answers;

class BotAnswerJobTest {

  private final CodeReviewSettings settings = mock(CodeReviewSettings.class);
  private final ReviewSubjects subjects = mock(ReviewSubjects.class);
  private final BotAnswers answers = mock(BotAnswers.class);
  private final ConfigService configService = mock(ConfigService.class, Answers.RETURNS_DEEP_STUBS);
  private final BotAnswerJob job = new BotAnswerJob(settings, subjects, answers, configService);

  @ParameterizedTest
  @CsvSource({"t1, true", "t1, false", "'', false"})
  void answersNothingOnOwnRequestOrWithoutPostOthers(String taskId, boolean postOthers) {
    Subject subject = new Subject("shop", "https://h/a/b/7", "git@h:a/b.git", taskId);
    when(settings.load()).thenReturn(new Settings(true, postOthers, 5000, 1, false));
    when(configService.load().role(CodeReviewSettings.ROLE).modelOrInherited()).thenReturn("m");
    when(subjects.list()).thenReturn(new ReviewSubjects.Listing(List.of(subject), Set.of()));

    job.run();

    verifyNoInteractions(answers);
  }

  @Test
  void answersBotOnRequestNoTaskHoldsWithPostOthersAndFaultsWithTheCauseItMet() {
    Subject subject = new Subject("shop", "https://h/a/b/7", "git@h:a/b.git", "");
    Settings read = new Settings(true, true, 5000, 1, false);
    when(settings.load()).thenReturn(read);
    when(configService.load().role(CodeReviewSettings.ROLE).modelOrInherited()).thenReturn("m");
    when(subjects.list()).thenReturn(new ReviewSubjects.Listing(List.of(subject), Set.of()));
    when(answers.answer(subject, read, "m")).thenReturn(JobOutcome.faulted("the host refused"));

    JobOutcome outcome = job.run();

    verify(answers).answer(subject, read, "m");
    assertThat(outcome).isEqualTo(JobOutcome.faulted("the host refused"));
  }

  @Test
  void answersNothingWhenTheRoleIsOff() {
    when(settings.load()).thenReturn(new Settings(false, true, 5000, 1, false));

    job.run();

    verify(subjects, never()).list();
  }
}
