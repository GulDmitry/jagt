package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.task.deploy.ShipConfig;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.util.List;
import java.util.Map;
import lombok.With;
import org.jspecify.annotations.Nullable;

@With
public record TestProjectConfigBuilder(
    ProjectConfig.Repository repository,
    ProjectConfig.Branches branches,
    @Nullable String codeHost,
    ProjectConfig.Verify verify,
    ProjectConfig.Setup setup,
    ProjectConfig.Writes writes) {

  public static TestProjectConfigBuilder projectConfig() {
    return new TestProjectConfigBuilder(
        new ProjectConfig.Repository(
            "/repo", List.of(), null, List.of(), List.of(), null, null, null),
        new ProjectConfig.Branches("origin/main", "dev", null, Map.of(), null),
        null,
        new ProjectConfig.Verify(List.of(), null, List.of()),
        ProjectConfig.Setup.NONE,
        ProjectConfig.Writes.NONE);
  }

  public TestProjectConfigBuilder withBaseBranch(String baseBranch) {
    return withBranches(
        new ProjectConfig.Branches(
            baseBranch,
            branches.deployBranch(),
            branches.remote(),
            branches.baseByMarker(),
            branches.ship()));
  }

  public TestProjectConfigBuilder withDeployBranch(@Nullable String deployBranch) {
    return withBranches(
        new ProjectConfig.Branches(
            branches.baseBranch(),
            deployBranch,
            branches.remote(),
            branches.baseByMarker(),
            branches.ship()));
  }

  public TestProjectConfigBuilder withRemote(@Nullable String remote) {
    return withBranches(
        new ProjectConfig.Branches(
            branches.baseBranch(),
            branches.deployBranch(),
            remote,
            branches.baseByMarker(),
            branches.ship()));
  }

  public TestProjectConfigBuilder withBaseByMarker(Map<String, String> baseByMarker) {
    return withBranches(
        new ProjectConfig.Branches(
            branches.baseBranch(),
            branches.deployBranch(),
            branches.remote(),
            baseByMarker,
            branches.ship()));
  }

  public TestProjectConfigBuilder withShip(@Nullable ShipConfig ship) {
    return withBranches(
        new ProjectConfig.Branches(
            branches.baseBranch(),
            branches.deployBranch(),
            branches.remote(),
            branches.baseByMarker(),
            ship));
  }

  public TestProjectConfigBuilder withPath(String path) {
    return withRepository(
        new ProjectConfig.Repository(
            path,
            List.of(),
            repository.about(),
            List.of(),
            repository.protectedPaths(),
            null,
            null,
            null));
  }

  public TestProjectConfigBuilder withAbout(@Nullable String about) {
    return withRepository(
        new ProjectConfig.Repository(
            repository.path(),
            List.of(),
            about,
            List.of(),
            repository.protectedPaths(),
            null,
            null,
            null));
  }

  public TestProjectConfigBuilder withUrl(@Nullable String url) {
    return withRepository(
        new ProjectConfig.Repository(
            repository.path(),
            List.of(),
            repository.about(),
            List.of(),
            repository.protectedPaths(),
            url,
            null,
            null));
  }

  public TestProjectConfigBuilder withProtectedPaths(List<String> protectedPaths) {
    return withRepository(
        new ProjectConfig.Repository(
            repository.path(),
            List.of(),
            repository.about(),
            List.of(),
            protectedPaths,
            null,
            null,
            null));
  }

  public TestProjectConfigBuilder withVerifyCommand(List<String> command) {
    return withVerify(
        new ProjectConfig.Verify(
            command, verify.minutes(), verify.requiredChecks(), verify.reportTemplate()));
  }

  public TestProjectConfigBuilder withVerifyMinutes(@Nullable Integer minutes) {
    return withVerify(
        new ProjectConfig.Verify(
            verify.command(), minutes, verify.requiredChecks(), verify.reportTemplate()));
  }

  public TestProjectConfigBuilder withRequiredChecks(List<String> checks) {
    return withVerify(
        new ProjectConfig.Verify(
            verify.command(), verify.minutes(), checks, verify.reportTemplate()));
  }

  public TestProjectConfigBuilder withReportTemplate(List<String> sections) {
    return withVerify(
        new ProjectConfig.Verify(
            verify.command(), verify.minutes(), verify.requiredChecks(), sections));
  }

  public ProjectConfig build() {
    return new ProjectConfig(
        repository,
        branches,
        new ProjectConfig.CodeHost(
            codeHost,
            ProjectConfig.Naming.NONE,
            List.of(),
            List.of(),
            List.of(),
            writes,
            List.of(),
            ProjectConfig.Review.NONE),
        verify,
        setup);
  }
}
