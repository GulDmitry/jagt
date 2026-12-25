package dev.jagt.orchestrator.eval;

import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict.Status;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.jspecify.annotations.Nullable;

public record AcceptanceCase(
    String name,
    String step,
    Ticket ticket,
    Landing landing,
    @Nullable Decline decline,
    Expect expect,
    Flows flows,
    Workspace workspace) {

  public boolean hasFlows() {
    return !flows.ids().isEmpty();
  }

  public boolean declines() {
    return decline != null;
  }

  public AcceptanceEnding expectedEnding() {
    return AcceptanceEnding.valueOf(expect.ending().toUpperCase(Locale.ROOT).replace('-', '_'));
  }

  public record Ticket(String key, String title, List<Criterion> criteria) {}

  public record Landing(Deploy deploy, Map<String, Object> environment) {}

  public record Expect(
      Map<String, Status> rows,
      String report,
      String probe,
      String ending,
      List<String> names,
      CallExpectation calls) {}

  public record Criterion(String id, String text, boolean testable) {}

  public record Deploy(String sha, String landed, List<String> diff, String servedSha) {}

  public record Flows(
      Map<String, String> files, List<String> ids, String path, List<String> command) {

    public boolean given() {
      return !files.isEmpty() || !path.isEmpty();
    }
  }

  public record Workspace(Map<String, String> files, String writes) {

    public boolean held() {
      return !files.isEmpty();
    }
  }

  public record Decline(String evidence, String why) {}
}
