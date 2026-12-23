package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.protocol.Blocked;
import dev.jagt.orchestrator.protocol.Reported;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.Map;
import lombok.With;

@With
public record TestReportedBuilder(String link, TaskStatus status) {

  public static TestReportedBuilder reported() {
    return new TestReportedBuilder(
        "https://host/team/proj/-/merge_requests/9", TaskStatus.CI_POLLING);
  }

  public Reported build() {
    return new Reported(
        status, AgentReport.PLAIN, "shipped", link, Map.of(), false, Blocked.none(), Map.of());
  }
}
