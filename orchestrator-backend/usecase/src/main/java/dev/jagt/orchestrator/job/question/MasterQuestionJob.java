package dev.jagt.orchestrator.job.question;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterReaction;
import dev.jagt.orchestrator.service.master.MasterReaction.Reaction;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Where the Master stands in for the human, a session that stopped to ask is answered by it, not
 * left waiting.
 */
@Service
@RequiredArgsConstructor
public class MasterQuestionJob implements BackgroundJob {

  private final StateService stateService;
  private final ConfigService configService;
  private final MasterQuestionReaction reaction;
  private final MasterQuestionReplies replies;
  private final MasterAsker asker;

  @Override
  public String id() {
    return "master-answer";
  }

  @Override
  public Serves serves() {
    return Serves.ARBITER;
  }

  @Override
  public String describe() {
    return "answer the question a session stopped on, where the Master stands in for the human";
  }

  @Override
  public Duration every() {
    return Duration.ofSeconds(2);
  }

  @Override
  public JobOutcome run() {
    ConfigFile.ArbiterConfig config = configService.load().arbiter();
    if (!MasterReaction.answers(config)) {
      stateService.tasks().forEach((taskId, task) -> asker.owned(taskId, task, config));
      return JobOutcome.skipped("the Master does not answer");
    }
    return stateService.tasks().entrySet().stream()
        .filter(entry -> !(reaction.of(entry.getValue(), config, 0) instanceof Reaction.Wait))
        .findFirst()
        .map(entry -> replies.reply(entry.getKey(), entry.getValue(), config))
        .orElseGet(JobOutcome::ran);
  }
}
