package dev.jagt.orchestrator.job.verdict;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import org.junit.jupiter.api.Test;

class MasterReviewJobReviewableTest {

  @Test
  void leavesRoundWhoseQuestionTheMasterAnswersToTheAnswerNotTheReview() {
    TaskState asking =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
            .standing(sb -> sb.message("override the gate?").report(AgentReport.QUESTION))
            .build();

    boolean reviewable = MasterReviewJob.reviewable(asking, false, true);

    assertThat(reviewable).isFalse();
  }

  @Test
  void handsPlanNobodyReadYetToTheMaster() {
    TaskState planned =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.PLAN_PENDING)
            .standing(sb -> sb.message("plan written"))
            .build();

    boolean reviewable = MasterReviewJob.reviewable(planned, false, true);

    assertThat(reviewable).isTrue();
  }

  @Test
  void readsPlanWhoseHandBackCarriesQuestionTheMasterAnswers() {
    TaskState planned =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.PLAN_PENDING)
            .standing(sb -> sb.message("plan revised, approve?").report(AgentReport.QUESTION))
            .build();

    boolean reviewable = MasterReviewJob.reviewable(planned, false, true);

    assertThat(reviewable).isTrue();
  }
}
