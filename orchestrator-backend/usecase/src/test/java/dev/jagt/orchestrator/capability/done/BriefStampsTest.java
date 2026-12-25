package dev.jagt.orchestrator.capability.done;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.command.TestFinishedTaskBuilder;
import dev.jagt.orchestrator.config.role.brief.RoleBriefs;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.FinishedTask;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;

class BriefStampsTest {

  private final RoleBriefs briefs = mock(RoleBriefs.class);
  private final ConfigService config = mock(ConfigService.class, Answers.RETURNS_DEEP_STUBS);
  private final BriefStamps stamps = new BriefStamps(briefs, config);

  @Test
  @Tag("scenario:refine/a-finished-task-names-its-briefs")
  void stampsTheBriefDigestsAndTheMasterModelInForce() {
    when(briefs.digests()).thenReturn(Map.of("master", "3f2a9c1b0d4e", "session", "aa11bb22cc33"));
    when(config.load().arbiter().modelOrInherited()).thenReturn("opus");

    FinishedTask stamped = stamps.stamp(TestFinishedTaskBuilder.finishedTask().build());

    assertThat(stamped.stamp())
        .isEqualTo(
            new FinishedTask.Stamp(
                Map.of("master", "3f2a9c1b0d4e", "session", "aa11bb22cc33"), "opus"));
  }

  @Test
  @Tag("scenario:refine/a-finished-task-names-its-briefs")
  void leavesTheModelOutWhereTheMasterInheritsTheCli() {
    when(briefs.digests()).thenReturn(Map.of("master", "3f2a9c1b0d4e"));
    when(config.load().arbiter().modelOrInherited()).thenReturn("");

    FinishedTask stamped = stamps.stamp(TestFinishedTaskBuilder.finishedTask().build());

    assertThat(stamped.stamp().masterModel()).isNull();
  }
}
