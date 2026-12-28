package dev.jagt.orchestrator.job.merged;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.service.repo.MergedRequests;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class MergedReadJobUnrecordedTest {

  @Test
  @Tag("scenario:git/a-request-opened-with-an-mcp-tool")
  void readsTheRequestOfHandedBackTaskWhereNoneIsRecorded() {
    UnrecordedRequests unrecorded = mock(UnrecordedRequests.class);
    TaskState handedBack = TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build();

    new MergedReadJob(mock(MergedRequests.class), unrecorded).runOn(Map.of("ABC-42", handedBack));

    verify(unrecorded).record("ABC-42", handedBack);
  }
}
