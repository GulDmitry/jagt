package dev.jagt.orchestrator.service.deploy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DeployTargetsTest {

  private final ConfigService config = mock(ConfigService.class);
  private final DeployTargets targets = new DeployTargets(config);

  @Test
  void namesTheDeployBranchProjectIsConfiguredWith() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of("api", new ProjectConfig("/srv/api", "origin/main", "dev", List.of()))));

    assertThat(targets.deployBranch("api")).contains("dev");
  }

  @Test
  void namesNoDeployBranchForProjectConfiguredWithBlankOne() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of("api", new ProjectConfig("/srv/api", "origin/main", " ", List.of()))));

    assertThat(targets.deployBranch("api")).isEmpty();
  }

  @Test
  void namesNoDeployBranchForProjectThatIsNoLongerConfigured() {
    when(config.load()).thenReturn(ConfigFile.defaults());

    assertThat(targets.deployBranch("gone")).isEmpty();
  }

  @Test
  void landsOnlyTheOpenRepositoryWhereTheOtherRequestMerged() {
    when(config.project("api"))
        .thenReturn(new ProjectConfig("/srv/api", "origin/main", "dev", List.of()));
    when(config.project("specs"))
        .thenReturn(new ProjectConfig("/srv/specs", "origin/main", "dev", List.of()));
    TaskState task =
        TaskStateBuilder.of(null, null, TaskStatus.REVIEWED)
            .repos(
                List.of(
                    TaskRepo.of("api", "/wt-api").withMrUrl("http://mr/api"),
                    TaskRepo.of("specs", "/wt-specs")
                        .withMrUrl("http://mr/specs")
                        .withMergedByHost()))
            .build();

    assertThat(targets.deployable(task))
        .extracting(DeployTargets.Target::project)
        .containsExactly("api");
  }

  @Test
  void skipsTheOpenRepositoryThatNamesNoDeployBranchBesideOneThatDoes() {
    when(config.project("api"))
        .thenReturn(new ProjectConfig("/srv/api", "origin/main", "dev", List.of()));
    when(config.project("web"))
        .thenReturn(new ProjectConfig("/srv/web", "origin/main", null, List.of()));
    TaskState task =
        TaskStateBuilder.of(null, null, TaskStatus.REVIEWED)
            .repos(
                List.of(
                    TaskRepo.of("api", "/wt-api").withMrUrl("http://mr/api"),
                    TaskRepo.of("web", "/wt-web").withMrUrl("http://mr/web")))
            .build();

    assertThat(targets.skipped(task))
        .extracting(DeployTargets.Target::project)
        .containsExactly("web");
    assertThat(targets.deployable(task))
        .extracting(DeployTargets.Target::project)
        .containsExactly("api");
  }

  @Test
  void stillNamesOneLandedTargetWhoseRequestMergedAfterItsDeploy() {
    when(config.project("api"))
        .thenReturn(new ProjectConfig("/srv/api", "origin/main", "dev", List.of()));
    TaskState task =
        TaskStateBuilder.of(null, null, TaskStatus.DEPLOYED)
            .repos(
                List.of(
                    TaskRepo.of("api", "/wt-api").withMrUrl("http://mr/api").withMergedByHost()))
            .work(wb ->
                wb.deployment(
                    new Deployment(
                        1,
                        List.of(Deployment.Target.of("api", "dev").withMerge("cafebabe1234")),
                        1,
                        null)))
            .build();

    assertThat(targets.landed(task))
        .extracting(DeployTargets.Target::project)
        .containsExactly("api");
  }

  @Test
  void isUndeployableWhereTheOnlyOpenRepositoryNamesNoDeployBranch() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "api", new ProjectConfig("/srv/api", "origin/main", "dev", List.of()),
                        "web", new ProjectConfig("/srv/web", "origin/main", null, List.of()))));
    TaskState task =
        TaskStateBuilder.of(null, null, TaskStatus.REVIEWED)
            .repos(
                List.of(
                    TaskRepo.of("api", "/wt-api").withMrUrl("http://mr/api").withMergedByHost(),
                    TaskRepo.of("web", "/wt-web").withMrUrl("http://mr/web")))
            .build();

    assertThat(targets.undeployable(task)).isTrue();
  }

  @Test
  void isDeployableWhereAnOpenRepositoryNamesOneDeployBranch() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "api", new ProjectConfig("/srv/api", "origin/main", "dev", List.of()),
                        "web", new ProjectConfig("/srv/web", "origin/main", null, List.of()))));
    TaskState task =
        TaskStateBuilder.of(null, null, TaskStatus.REVIEWED)
            .repos(
                List.of(
                    TaskRepo.of("api", "/wt-api").withMrUrl("http://mr/api"),
                    TaskRepo.of("web", "/wt-web").withMrUrl("http://mr/web")))
            .build();

    assertThat(targets.undeployable(task)).isFalse();
  }
}
