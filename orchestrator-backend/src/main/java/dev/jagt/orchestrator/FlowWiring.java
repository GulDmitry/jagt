package dev.jagt.orchestrator;

import dev.jagt.orchestrator.capability.stop.DeployLiftsStop;
import dev.jagt.orchestrator.capability.stop.LiftRerunsRedDeploy;
import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.flow.WithheldPrecondition;
import dev.jagt.orchestrator.flow.capability.Capabilities;
import dev.jagt.orchestrator.flow.capability.CapabilityInterceptor;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.capability.TaskCapability;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.journal.MoveJournal;
import dev.jagt.orchestrator.service.reach.ReducerFaults;
import dev.jagt.orchestrator.service.role.InstalledRoles;
import dev.jagt.orchestrator.service.stop.StopLifts;
import dev.jagt.orchestrator.service.stop.TaskStops;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@Slf4j
public class FlowWiring {

  @Bean
  public TaskChart taskChart(InstalledRoles roles) {
    return new TaskChart(roles.composition());
  }

  @Bean
  public FlowRules flowRules(TaskChart chart) {
    return new FlowRules(chart);
  }

  @Bean
  public Checkers checkers(TaskChart chart) {
    return new Checkers(chart);
  }

  @Bean
  public TaskReducer taskReducer(TaskChart chart, ReducerFaults faults, MoveJournal journal) {
    return new TaskReducer(
        chart,
        stale ->
            log.atInfo()
                .setMessage("read dropped stale")
                .addKeyValue("alias", stale.alias())
                .addKeyValue("kind", stale.kind())
                .addKeyValue("from", stale.readAt())
                .addKeyValue("to", stale.current())
                .log(),
        faults::unclassified,
        faults::violated,
        journal::record);
  }

  @Bean
  public Capabilities capabilities(
      List<TaskCapability> declared, List<CapabilityInterceptor> around, StateService tasks) {
    List<CapabilityInterceptor> withheld =
        Arrays.stream(TaskAction.values())
            .filter(TaskAction::withholdable)
            .<CapabilityInterceptor>map(action -> new WithheldPrecondition(action, tasks))
            .toList();
    Capabilities capabilities =
        new Capabilities(declared, Stream.concat(around.stream(), withheld.stream()).toList());
    capabilities
        .takeovers()
        .forEach(takeover ->
            log.atInfo()
                .setMessage("capability takes over")
                .addKeyValue("takeover", takeover)
                .log());
    return capabilities;
  }

  @Bean
  public CapabilityInterceptor deployLiftsStop(TaskStops stops, StopLifts lifts) {
    return new DeployLiftsStop(stops, lifts);
  }

  @Bean
  public CapabilityInterceptor liftRerunsRedDeploy(StateService stateService, CodeHost codeHost) {
    return new LiftRerunsRedDeploy(stateService, codeHost);
  }
}
