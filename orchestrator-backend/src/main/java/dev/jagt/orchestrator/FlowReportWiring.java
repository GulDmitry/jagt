package dev.jagt.orchestrator;

import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.DeployReports;
import dev.jagt.orchestrator.flow.FlowReports;
import dev.jagt.orchestrator.flow.Reconciliations;
import dev.jagt.orchestrator.flow.ReducingStore;
import dev.jagt.orchestrator.flow.ReportRules;
import dev.jagt.orchestrator.flow.ReportWrites;
import dev.jagt.orchestrator.flow.StandingClaims;
import dev.jagt.orchestrator.flow.TaskChart;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FlowReportWiring {

  @Bean
  public ReportRules reportRules(TaskChart chart) {
    return new ReportRules(chart);
  }

  @Bean
  public ReportWrites reportWrites(Clock clock, Checkers checkers) {
    return new ReportWrites(clock, checkers);
  }

  @Bean
  public FlowReports flowReports(
      ReducingStore tasks, Checkers checkers, ReportRules rules, ReportWrites writes) {
    return new FlowReports(tasks, checkers, rules, writes);
  }

  @Bean
  public StandingClaims standingClaims(ReducingStore tasks, Clock clock, FlowReports reports) {
    return new StandingClaims(tasks, clock, reports);
  }

  @Bean
  public DeployReports deployReports(ReducingStore tasks, Clock clock) {
    return new DeployReports(tasks, clock);
  }

  @Bean
  public Reconciliations reconciliations(ReducingStore tasks, Clock clock) {
    return new Reconciliations(tasks, clock);
  }
}
