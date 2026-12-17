package dev.jagt.orchestrator.adapter.codehost.offline;

import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.adapter.codehost.PipelineDriver;
import dev.jagt.orchestrator.adapter.codehost.RequestDriver;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** No pipeline is read, so a deploy settles on the address no host has. */
@Component
public class NoCodeHost extends OfflineCodeHost {

  public static final String ID = ProjectConfig.NO_CODE_HOST;

  @Override
  public String id() {
    return ID;
  }

  @Override
  public PipelineDriver pipelines() {
    return new NoPipelines();
  }

  @Override
  public RequestDriver requests() {
    return new NoRequests();
  }

  private static final class NoPipelines extends Pipelines {

    @Override
    public Answer<String> retryFailed(HostSettings host, String pipelineUrl) {
      return Answer.failed(TokenUsage.NONE, host.selectedBy() + " is none: nothing is re-run");
    }

    @Override
    public Answer<CommitPipeline> onCommit(HostSettings host, String remoteUrl, String sha) {
      return new Answer<>(Optional.of(CommitPipeline.unhosted()), TokenUsage.NONE);
    }
  }

  private static final class NoRequests extends Requests {

    @Override
    public Answer<String> closeRequest(HostSettings host, String requestUrl) {
      return Answer.failed(TokenUsage.NONE, host.selectedBy() + " is none: no request is closed");
    }
  }
}
