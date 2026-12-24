package dev.jagt.orchestrator.service.repo;

import static dev.jagt.orchestrator.service.repo.TestRequestLabelsConfigBuilder.requestLabelsConfig;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.testing.FakeCodeHost;
import java.util.List;
import java.util.Map;
import lombok.With;

@With
public record TestRequestLabellingBuilder(Map<String, List<String>> labels) {

  public static TestRequestLabellingBuilder requestLabelling() {
    return new TestRequestLabellingBuilder(Map.of());
  }

  public RequestLabelling build() {
    return new RequestLabelling(
        new FakeCodeHost(Answer.unavailable()), requestLabelsConfig().withLabels(labels).build());
  }
}
