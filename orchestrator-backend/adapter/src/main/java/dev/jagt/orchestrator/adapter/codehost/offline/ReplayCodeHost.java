package dev.jagt.orchestrator.adapter.codehost.offline;

import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.adapter.codehost.PipelineDriver;
import dev.jagt.orchestrator.adapter.codehost.RequestDriver;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.task.observe.HostId;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * A replayed run reaches no host: every failure reads as the code's, every commit as green, every
 * request's round as one open-less round at a head that never moves, and nothing is re-run.
 */
@Component
public class ReplayCodeHost extends OfflineCodeHost {

  public static final String ID = "replay";

  private static final HostId HEAD = new HostId("replay");

  @Override
  public String id() {
    return ID;
  }

  @Override
  public PipelineDriver pipelines() {
    return new ReplayPipelines();
  }

  @Override
  public RequestDriver requests() {
    return new ReplayRequests();
  }

  private static final class ReplayPipelines extends Pipelines {

    @Override
    public Answer<String> retryFailed(HostSettings host, String pipelineUrl) {
      return Answer.failed(TokenUsage.NONE, "a replayed run sends nothing to a host");
    }

    @Override
    public Answer<CommitPipeline> onCommit(HostSettings host, String remoteUrl, String sha) {
      return new Answer<>(Optional.of(new CommitPipeline("success", "")), TokenUsage.NONE);
    }
  }

  private static final class ReplayRequests extends Requests {

    @Override
    public RoundIds roundIds(HostSettings host, String requestUrl) {
      return RoundIds.atHead(HEAD);
    }

    @Override
    public Answer<String> closeRequest(HostSettings host, String requestUrl) {
      return Answer.failed(TokenUsage.NONE, "a replayed run sends nothing to a host");
    }
  }
}
