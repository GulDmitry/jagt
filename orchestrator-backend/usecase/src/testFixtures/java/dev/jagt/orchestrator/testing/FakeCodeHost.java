package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.port.codehost.RequestDraft;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

public class FakeCodeHost extends FakeHostPipelines implements CodeHost {

  private static final String REQUEST_MARKER = "/pull/";

  private final Map<Branch, String> open = new HashMap<>();

  public FakeCodeHost withOpenRequest(String remoteUrl, String branch, String requestUrl) {
    open.put(new Branch(remoteUrl, branch), requestUrl);
    return this;
  }

  @Override
  public Reading<String> openRequestOf(String project, String remoteUrl, String branch) {
    return new Reading.Read<>(open.getOrDefault(new Branch(remoteUrl, branch), ""));
  }

  @Override
  public Answer<String> openRequest(String project, String remoteUrl, RequestDraft draft) {
    Branch key = new Branch(remoteUrl, draft.branch());
    return said(
        open.computeIfAbsent(
            key, _ -> remoteUrl.replaceFirst("\\.git$", "") + REQUEST_MARKER + (open.size() + 1)));
  }

  @Override
  public Answer<String> closeRequest(
      String project, @Nullable String remoteUrl, String requestUrl) {
    if (open.values().removeIf(requestUrl::equals)) {
      return said("closed " + requestUrl);
    }
    return Answer.failed(TokenUsage.NONE, "no open request at " + requestUrl);
  }

  @Override
  public Reading<OpenThreads> openThreads(String project, String requestUrl) {
    return new Reading.Read<>(OpenThreads.NONE);
  }

  @Override
  public Reading<List<String>> resolvedNotes(String project, String requestUrl) {
    return new Reading.Read<>(List.of());
  }

  @Override
  public Answer<String> labelRequest(String project, String requestUrl, List<String> labels) {
    return Answer.unavailable();
  }

  @Override
  public Reading<String> requestFingerprint(String project, String requestUrl) {
    return new Reading.Gone<>();
  }

  @Override
  public Reading<String> requestTitle(String project, String requestUrl) {
    return new Reading.Gone<>();
  }

  @Override
  public RoundIds roundIds(String project, String requestUrl, String pipelineUrl) {
    return RoundIds.unread(Observation.Cause.FAILED);
  }

  private record Branch(String remoteUrl, String name) {}
}
