package dev.jagt.orchestrator.board;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.job.scheduler.JobScheduler;
import dev.jagt.orchestrator.service.StateService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardNoLiveJobTest extends BoardPageContext {

  private final JobScheduler jobs;

  @Autowired
  BoardNoLiveJobTest(FakeBreakableJob breakable, StateService state, JobScheduler jobs) {
    super(breakable, state);
    this.jobs = jobs;
  }

  @Test
  @Tag("scenario:engineering/a-board-test-schedules-a-production-job")
  void onlyTheBreakableJobIsScheduledInTheBoardContext() {
    assertThat(jobs.statuses(0)).extracting(JobScheduler.Status::id).containsExactly("breakable");
  }
}
