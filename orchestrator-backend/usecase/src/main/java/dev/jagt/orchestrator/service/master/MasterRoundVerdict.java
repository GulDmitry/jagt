package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.service.report.RoundVerdict;
import dev.jagt.orchestrator.task.TaskState;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class MasterRoundVerdict implements RoundVerdict {

  private final MasterReview review;

  @Override
  public Optional<String> of(TaskState task) {
    return review.of(task).filter(read -> read.answers(task)).map(MasterVerdict::said);
  }
}
