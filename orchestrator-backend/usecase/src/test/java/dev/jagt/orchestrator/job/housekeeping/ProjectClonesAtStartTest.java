package dev.jagt.orchestrator.job.housekeeping;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.port.PortFailure;
import org.junit.jupiter.api.Test;

class ProjectClonesAtStartTest {

  private final ProjectClonesJob clones = mock(ProjectClonesJob.class);
  private final ProjectClonesAtStart start = new ProjectClonesAtStart(clones);

  @Test
  void runsTheClonesOnce() {
    when(clones.run()).thenReturn(JobOutcome.ran());

    start.cloneAtStart();

    verify(clones).run();
  }

  @Test
  void startsWithoutTheConfigurationItCannotRead() {
    when(clones.run()).thenThrow(new PortFailure("jagt.yml unreadable"));

    assertThatCode(start::cloneAtStart).doesNotThrowAnyException();
  }
}
