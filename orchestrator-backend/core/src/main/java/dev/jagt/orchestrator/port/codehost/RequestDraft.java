package dev.jagt.orchestrator.port.codehost;

import java.util.List;

/**
 * A request jagt itself proposes: {@code branch} into {@code target}, carrying {@code labels} when
 * it is created.
 */
public record RequestDraft(
    String branch, String target, String title, String description, List<String> labels) {

  public RequestDraft {
    labels = labels == null ? List.of() : List.copyOf(labels);
  }

  public RequestDraft(String branch, String target, String title, String description) {
    this(branch, target, title, description, List.of());
  }

  public RequestDraft withLabels(List<String> named) {
    return new RequestDraft(branch, target, title, description, named);
  }
}
