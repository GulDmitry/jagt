package dev.jagt.orchestrator.job.fault;

import static dev.jagt.orchestrator.service.TestFixedConfigServiceBuilder.fixedConfigService;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.job.refine.RefineCursors;
import dev.jagt.orchestrator.job.refine.RefineJob;
import dev.jagt.orchestrator.job.refine.RefineProposals;
import dev.jagt.orchestrator.job.refine.RefineRun;
import dev.jagt.orchestrator.job.refine.RefineSettings;
import dev.jagt.orchestrator.job.refine.RequestProposer;
import dev.jagt.orchestrator.job.refine.RequestSettling;
import dev.jagt.orchestrator.job.refine.proposal.ClassLedger;
import dev.jagt.orchestrator.job.refine.proposal.Clusters;
import dev.jagt.orchestrator.job.refine.proposal.ItemClasses;
import dev.jagt.orchestrator.job.refine.source.RecordLines;
import dev.jagt.orchestrator.job.refine.source.RefineSources;
import dev.jagt.orchestrator.job.refine.source.StopsSource;
import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.RoleConfig;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

final class FaultRefineModel {

  private final Path root;

  FaultRefineModel(Path root) {
    this.root = root;
  }

  RefineJob build(Clock clock) {
    var mapper = new JsonMapper();
    var layout = new Layout(root, null);
    OrchestratorPaths paths = mock(OrchestratorPaths.class);
    when(paths.root()).thenReturn(root);
    ConfigFile on = ConfigFile.defaults().withRoles(Map.of("refine", new RoleConfig(true, null)));
    return new RefineJob(
        new RefineSettings(fixedConfigService().withConfig(on).build(), paths),
        new RefineRun(
            new RefineSources(
                List.of(new StopsSource(new RecordLines(mapper), new RecordPaths(layout)))),
            new RefineCursors(mapper, layout),
            clock),
        new RefineProposals(
            new ItemClasses(), new ClassLedger(mapper, layout), new Clusters(clock)),
        mock(RequestSettling.class),
        mock(RequestProposer.class, _ -> new RequestProposer.OpenedRequests(0, "")));
  }
}
