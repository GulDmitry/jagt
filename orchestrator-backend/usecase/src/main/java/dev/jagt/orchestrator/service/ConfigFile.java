package dev.jagt.orchestrator.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import dev.jagt.orchestrator.config.declared.LoopBreakerConfig;
import dev.jagt.orchestrator.config.declared.ViewerConfig;
import dev.jagt.orchestrator.config.outside.NotificationsConfig;
import dev.jagt.orchestrator.config.outside.OutsideConfig;
import dev.jagt.orchestrator.config.outside.TrackerConfig;
import dev.jagt.orchestrator.config.review.ArbiterConfig;
import dev.jagt.orchestrator.config.review.AutoReviewConfig;
import dev.jagt.orchestrator.config.review.CodeReviewConfig;
import dev.jagt.orchestrator.config.review.DeployConfig;
import dev.jagt.orchestrator.config.review.ReviewingConfig;
import dev.jagt.orchestrator.config.session.AgentConfig;
import dev.jagt.orchestrator.config.session.RoleConfig;
import dev.jagt.orchestrator.config.session.SessionsConfig;
import dev.jagt.orchestrator.config.session.WorktreeConfig;
import dev.jagt.orchestrator.flow.LoopBreaker;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.AccessLevel;
import lombok.With;
import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
@With
public record ConfigFile(
    Map<String, ProjectConfig> projects,
    @With(AccessLevel.NONE) @Nullable ViewerConfig viewer,
    @With(AccessLevel.NONE) @Nullable ArchiveConfig archive,
    @JsonUnwrapped SessionsConfig sessions,
    @JsonUnwrapped ReviewingConfig reviewing,
    @JsonUnwrapped OutsideConfig outside) {

  /** Whether the project has no code host: it has no remote, or its {@code codeHost} says none. */
  public boolean hasNoCodeHost(String project) {
    ProjectConfig declared = projects.get(project);
    return (declared != null && declared.gitRemote().local())
        || codeHostNamed(project).filter(ProjectConfig.NO_CODE_HOST::equalsIgnoreCase).isPresent();
  }

  /**
   * The kind the project's own {@code codeHost} names, else the orchestrator's; empty where neither
   * does.
   */
  public Optional<String> codeHostNamed(String project) {
    ProjectConfig declared = projects.get(project);
    String own = declared == null ? null : declared.codeHost();
    String kind = own == null || own.isBlank() ? outside.codeHost() : own;
    return kind == null || kind.isBlank() ? Optional.empty() : Optional.of(kind.strip());
  }

  /**
   * The server the project's own {@code codeHostMcpServer} names, else the orchestrator's; empty
   * where neither does.
   */
  public Optional<String> codeHostMcpServerNamed(String project) {
    ProjectConfig declared = projects.get(project);
    String own = declared == null ? null : declared.codeHostMcpServer();
    String server = own == null || own.isBlank() ? outside.codeHostMcpServer() : own;
    return server == null || server.isBlank() ? Optional.empty() : Optional.of(server.strip());
  }

  public static ConfigFile defaults() {
    return new ConfigFile(
        Map.of(),
        null,
        null,
        new SessionsConfig(null, null, null, null, null, null, null),
        new ReviewingConfig(null, null, null, null),
        new OutsideConfig(null, null, null, null, null));
  }

  public ConfigFile withAgent(@Nullable AgentConfig agent) {
    return withSessions(sessions.withAgent(agent));
  }

  public ConfigFile withRoles(@Nullable Map<String, RoleConfig> roles) {
    return withSessions(sessions.withRoles(roles));
  }

  public ConfigFile withConflictStallMinutes(@Nullable Integer minutes) {
    return withSessions(sessions.withStallMinutes(minutes));
  }

  public ConfigFile withCodeReview(@Nullable CodeReviewConfig codeReview) {
    return withReviewing(reviewing.withCodeReview(codeReview));
  }

  public ConfigFile withAutoReview(@Nullable AutoReviewConfig autoReview) {
    return withReviewing(reviewing.withAutoReview(autoReview));
  }

  public ConfigFile withArbiter(@Nullable ArbiterConfig arbiter) {
    return withReviewing(reviewing.withArbiter(arbiter));
  }

  public ConfigFile withTracker(@Nullable TrackerConfig tracker) {
    return withOutside(outside.withTracker(tracker));
  }

  public ConfigFile withCodeHost(@Nullable String codeHost) {
    return withOutside(outside.withCodeHost(codeHost));
  }

  public ConfigFile withNotifications(@Nullable NotificationsConfig notifications) {
    return withOutside(outside.withNotifications(notifications));
  }

  public @Nullable String codeHost() {
    return outside.codeHost();
  }

  public NotificationsConfig notifications() {
    return outside.notifications() == null
        ? NotificationsConfig.defaults()
        : outside.notifications();
  }

  public Duration conflictStallOrDefault() {
    Integer minutes = sessions.stallMinutes();
    return Duration.ofMinutes(minutes == null ? 20 : minutes);
  }

  /**
   * A ceiling rather than a queue: a board nobody can read is the failure this refuses, not a busy
   * machine.
   */
  public int maxTasksOrDefault() {
    Integer max = sessions.maxTasks();
    return max == null ? 50 : max;
  }

  /** The ship ceiling counts over the auto-review window. */
  public LoopBreaker loopBreakerOrDefault() {
    LoopBreakerConfig config = loopBreaker();
    return new LoopBreaker(
        config.stalledRoundsOrDefault(),
        config.shipsOrDefault(),
        config.roundsOrDefault(),
        config.perHourOrDefault(),
        Duration.ofHours(autoReview().windowHoursOrDefault()));
  }

  public LoopBreakerConfig loopBreaker() {
    return sessions.loopBreaker() == null ? LoopBreakerConfig.defaults() : sessions.loopBreaker();
  }

  public ArbiterConfig arbiter() {
    return reviewing.arbiter() == null ? ArbiterConfig.defaults() : reviewing.arbiter();
  }

  @Override
  public ViewerConfig viewer() {
    return viewer == null ? ViewerConfig.defaults() : viewer;
  }

  public CodeReviewConfig codeReview() {
    return reviewing.codeReview() == null ? CodeReviewConfig.defaults() : reviewing.codeReview();
  }

  public AgentConfig agent() {
    return sessions.agent() == null ? AgentConfig.defaults() : sessions.agent();
  }

  public WorktreeConfig worktree() {
    return sessions.worktree() == null ? WorktreeConfig.defaults() : sessions.worktree();
  }

  public DeployConfig deploy() {
    return reviewing.deploy() == null ? DeployConfig.defaults() : reviewing.deploy();
  }

  public AutoReviewConfig autoReview() {
    return reviewing.autoReview() == null ? AutoReviewConfig.defaults() : reviewing.autoReview();
  }

  public TrackerConfig tracker() {
    return outside.tracker() == null ? TrackerConfig.defaults() : outside.tracker();
  }

  public boolean anyCheckerEnabled(List<String> withJobs) {
    return withJobs.stream().anyMatch(id -> role(id).enabledOrDefault());
  }

  public List<String> unknownRoles(Collection<String> installed) {
    Map<String, RoleConfig> roles = sessions.roles();
    return roles == null
        ? List.of()
        : roles.keySet().stream().filter(id -> !installed.contains(id)).sorted().toList();
  }

  /** The role as {@code roles.<id>} writes it. */
  public RoleConfig role(String id) {
    Map<String, RoleConfig> roles = sessions.roles();
    RoleConfig written = roles == null ? null : roles.get(id);
    return written == null ? RoleConfig.defaults() : written;
  }

  @Override
  public ArchiveConfig archive() {
    return archive == null ? ArchiveConfig.defaults() : archive;
  }
}
