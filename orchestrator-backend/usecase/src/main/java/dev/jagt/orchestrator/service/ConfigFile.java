package dev.jagt.orchestrator.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import dev.jagt.orchestrator.flow.LoopBreaker;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.port.agent.Sandbox;
import dev.jagt.orchestrator.protocol.plan.SwitchJudgements;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.launch.TrackerMode;
import dev.jagt.orchestrator.task.master.MasterMode;
import dev.jagt.orchestrator.task.master.MasterRight;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.ticket.TicketScreen;
import java.nio.file.Path;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.AccessLevel;
import lombok.With;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.convert.DurationStyle;

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
@With
public record ConfigFile(
    Map<String, ProjectConfig> projects,
    @Nullable ViewerConfig viewer,
    @With(AccessLevel.NONE) @Nullable ArchiveConfig archive,
    @JsonUnwrapped Sessions sessions,
    @JsonUnwrapped Reviewing reviewing,
    @JsonUnwrapped Outside outside) {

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

  private static Duration parsed(String text, Duration unread) {
    try {
      return DurationStyle.detectAndParse(text.strip(), ChronoUnit.SECONDS);
    } catch (IllegalArgumentException _) {
      return unread;
    }
  }

  public static ConfigFile defaults() {
    return new ConfigFile(
        Map.of(),
        null,
        null,
        new Sessions(null, null, null, null, null, null, null),
        new Reviewing(null, null, null, null),
        new Outside(null, null, null, null, null));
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

  @With
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record Sessions(
      @Nullable AgentConfig agent,
      @With(AccessLevel.NONE) @Nullable WorktreeConfig worktree,
      @Nullable Map<String, RoleConfig> roles,
      @Nullable LoopBreakerConfig loopBreaker,
      @JsonProperty("conflictStallMinutes") @Nullable Integer stallMinutes,
      @With(AccessLevel.NONE) @Nullable Integer maxTasks,
      @JsonProperty("sessionMemoryMegabytes") @With(AccessLevel.NONE)
          @Nullable Integer sessionMb) {}

  @With
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record Reviewing(
      @Nullable CodeReviewConfig codeReview,
      @Nullable AutoReviewConfig autoReview,
      @JsonProperty("master") @Nullable ArbiterConfig arbiter,
      @With(AccessLevel.NONE) @Nullable DeployConfig deploy) {}

  @With
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record Outside(
      @Nullable TrackerConfig tracker,
      @Nullable String codeHost,
      @With(AccessLevel.NONE) @Nullable String codeHostMcpServer,
      @Nullable NotificationsConfig notifications,
      @With(AccessLevel.NONE) @Nullable JobsConfig jobs) {}

  /** Where points are told: the channels, and the routes that send a point to them. */
  @JsonIgnoreProperties(ignoreUnknown = true)
  @With
  public record NotificationsConfig(
      @Nullable Map<String, ChannelDef> channels,
      @Nullable Map<String, List<RouteDef>> points,
      @With(AccessLevel.NONE) @Nullable Map<String, StopDef> stops) {

    public static NotificationsConfig defaults() {
      return new NotificationsConfig(null, null, null);
    }

    public Map<String, StopDef> stopDefs() {
      return stops == null ? Map.of() : stops;
    }

    public Map<String, ChannelDef> channelDefs() {
      return channels == null ? Map.of() : channels;
    }

    public Map<String, List<RouteDef>> routeDefs() {
      return points == null ? Map.of() : points;
    }

    /**
     * One place a point is told: its kind and what the kind needs. A secret's environment variable
     * and a command are another kind's; a model call's are {@code prompt} (a file beside {@code
     * jagt.yml}), {@code tools} (MCP server names), {@code timeout} (as {@code 10m}), {@code model}
     * and {@code effort}.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ChannelDef(
        @Nullable String kind,
        @Nullable String webhookEnv,
        @Nullable List<String> command,
        @Nullable String prompt,
        @Nullable List<String> tools,
        @Nullable String timeout,
        @Nullable String model,
        @Nullable String effort) {}

    /**
     * One point told to one channel; an unset title or text is empty. {@code when} maps a
     * placeholder to {@code present}, {@code absent} or a value; {@code expires} is how long a
     * retry may go on.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RouteDef(
        @Nullable String channel,
        @Nullable String title,
        @Nullable String text,
        @Nullable Map<String, String> when,
        @Nullable String expires) {

      public Map<String, String> whenEntries() {
        return when == null ? Map.of() : when;
      }

      /** The written window, or empty where none is written or it is no positive duration. */
      public Optional<Duration> expiresWindow() {
        return Optional.ofNullable(expires)
            .map(text -> parsed(text, Duration.ZERO))
            .filter(Duration::isPositive);
      }
    }

    /** Who can end the stops of one reason. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record StopDef(@Nullable String role) {}
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  @With
  public record LoopBreakerConfig(
      @Nullable Integer stalledRounds,
      @Nullable Integer ships,
      @Nullable Integer rounds,
      @Nullable Integer perHour) {

    public static LoopBreakerConfig defaults() {
      return new LoopBreakerConfig(null, null, null, null);
    }

    public int perHourOrDefault() {
      return perHour == null ? 20 : perHour;
    }

    public int roundsOrDefault() {
      return rounds == null ? 3 : rounds;
    }

    public int stalledRoundsOrDefault() {
      return stalledRounds == null ? 3 : stalledRounds;
    }

    public int shipsOrDefault() {
      return ships == null ? 4 : ships;
    }
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  @With
  public record ViewerConfig(
      @With(AccessLevel.NONE) @Nullable String session,
      @Nullable String viewMode,
      @Nullable Boolean keepViewer) {

    public static final List<String> VIEW_MODES = List.of("shared", "tab-per-task");

    public static boolean knowsViewMode(String mode) {
      return VIEW_MODES.stream().anyMatch(known -> known.equalsIgnoreCase(mode));
    }

    public static ViewerConfig defaults() {
      return new ViewerConfig(null, null, null);
    }

    public boolean keepViewerOrDefault() {
      return keepViewer == null || keepViewer;
    }

    public boolean sharedView() {
      return viewMode == null || "shared".equalsIgnoreCase(viewMode);
    }
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  @With
  public record CodeReviewConfig(
      @Nullable String mrTitlePattern,
      @Nullable Boolean postReviewReplies,
      @JsonProperty("reviewReplyAuthors") @Nullable List<String> replyAuthors,
      @With(AccessLevel.NONE) @Nullable List<String> reviewBots) {

    public static CodeReviewConfig defaults() {
      return new CodeReviewConfig(null, null, null, null);
    }

    /** Accounts that are bots on every project, beside the host's own word. */
    public List<String> reviewBotsOrEmpty() {
      return reviewBots == null ? List.of() : reviewBots;
    }

    public String mrTitlePatternOrDefault() {
      return mrTitlePattern == null || mrTitlePattern.isBlank()
          ? "{ticket} {title}"
          : mrTitlePattern;
    }

    /**
     * Whether a ship posts EVERY drafted reply. False under an author filter, which leaves the
     * rest.
     */
    public boolean shipPostsEveryDraft() {
      return postReviewRepliesOrDefault() && reviewReplyAuthorsOrEmpty().isEmpty();
    }

    /** False: drafted replies stay in the worktree for the human, and only code is pushed. */
    public boolean postReviewRepliesOrDefault() {
      return postReviewReplies == null || postReviewReplies;
    }

    /**
     * When non-empty, replies are posted ONLY to threads whose author matches one of these
     * (case-insensitive substring). Empty = every thread.
     */
    public List<String> reviewReplyAuthorsOrEmpty() {
      return replyAuthors == null ? List.of() : replyAuthors;
    }
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  @JsonInclude(JsonInclude.Include.NON_NULL)
  @With
  public record AgentConfig(
      @JsonUnwrapped Models selection,
      @JsonUnwrapped Cadence cadence,
      @Nullable SandboxConfig sandbox,
      @Nullable AutoplanConfig autoplan,
      @Nullable VisualizeConfig visualize,
      @Nullable DiagnoseConfig diagnose,
      @With(AccessLevel.NONE) @Nullable Boolean endIdleAtTurnEnd) {

    public static AgentConfig defaults() {
      return new AgentConfig(
          new Models(null, null, null),
          new Cadence(null, null, null, null, null, null, null, null),
          null,
          null,
          null,
          null,
          null);
    }

    public AgentConfig withModels(@Nullable List<String> names) {
      return withSelection(selection.withModels(names));
    }

    public AgentConfig withProbeSeconds(@Nullable Integer seconds) {
      return withCadence(cadence.withProbeSeconds(seconds));
    }

    public AgentConfig withCacheLifetime(@Nullable String lifetime) {
      return withCadence(cadence.withCacheLifetime(lifetime));
    }

    public AgentConfig withNotesEvery(@Nullable String every) {
      return withCadence(cadence.withNotesEvery(every));
    }

    /**
     * Idle for this long, a session's prompt cache is gone; zero means a session is never judged
     * cold.
     */
    public Duration cacheLifetimeOrDefault() {
      return duration(cadence.cacheLifetime(), Duration.ofHours(1));
    }

    public boolean endIdleAtTurnEndOrDefault() {
      return endIdleAtTurnEnd != null && endIdleAtTurnEnd;
    }

    /** A session whose last call held more context than this takes a prompt fresh; zero: never. */
    public int contextLimitOrDefault() {
      Integer written = cadence.contextLimit();
      return written == null ? 150_000 : written;
    }

    /** Fresh starts for the context limit one task may take before it stops; below one: ten. */
    public int freshStartCapOrDefault() {
      Integer written = cadence.freshStartCap();
      return written == null || written < 1 ? 10 : written;
    }

    /**
     * How stale task_notes.md may be at a turn end before the session is asked once to rewrite it;
     * zero: never.
     */
    public Duration notesEveryOrDefault() {
      return duration(cadence.notesEvery(), Duration.ofMinutes(30));
    }

    /** How long a nudge sits in a window's input before Enter is pressed again. */
    public Duration submitWaitOrDefault() {
      return duration(cadence.submitWait(), Duration.ofMillis(700));
    }

    /** How long a command runs with no sign before it is quiet; zero: never. */
    public Duration commandHangOrDefault() {
      return duration(cadence.commandHang(), Duration.ofHours(1));
    }

    /** How often a nudge looks again at a window whose input holds a line the human is typing. */
    public Duration draftPollOrDefault() {
      return duration(cadence.draftPoll(), Duration.ofSeconds(1));
    }

    private static Duration duration(@Nullable String written, Duration unset) {
      return written == null || written.isBlank() ? unset : parsed(written, unset);
    }

    /** Written names replace the agent CLI's own list whole; none written keeps it. */
    public List<String> modelsFor(AgentRuntime runtime) {
      List<String> written = selection.models();
      return written == null || written.isEmpty() ? runtime.models() : written;
    }

    /**
     * The rungs, lowest first, the written ladder, else the agent's own; the first is where a
     * session starts. The agent's own is none where it cannot be told a model.
     */
    public List<Rung> tiersFor(AgentRuntime runtime) {
      List<Rung> written = selection.tiers();
      if (written != null && !written.isEmpty()) {
        return written;
      }
      return modelsFor(runtime).isEmpty() ? List.of() : runtime.tiers();
    }

    /** A tracker type to the number, from one, of the rung its tasks start on. */
    public Map<String, Integer> routes() {
      Map<String, Integer> written = selection.routes();
      return written == null ? Map.of() : written;
    }

    /** The index of the rung a task of this type starts on; the first where none is routed. */
    public int startRungFor(@Nullable String type, int rungs) {
      Integer number = type == null ? null : routes().get(type);
      return number == null || number < 1 || number > rungs ? 0 : number - 1;
    }

    public AutoplanConfig autoplanOrDefault() {
      return autoplan == null ? AutoplanConfig.defaults() : autoplan;
    }

    public VisualizeConfig visualizeOrDefault() {
      return visualize == null ? VisualizeConfig.defaults() : visualize;
    }

    public DiagnoseConfig diagnoseOrDefault() {
      return diagnose == null ? DiagnoseConfig.defaults() : diagnose;
    }

    /** The switches a session judges that are on, in {@link SwitchJudgements#NAMES} order. */
    public List<String> switchesOn() {
      Map<String, Boolean> on =
          Map.of(
              "autoplan",
              autoplanOrDefault().enabledOrDefault(),
              "visualize",
              visualizeOrDefault().enabledOrDefault(),
              "diagnose",
              diagnoseOrDefault().enabledOrDefault());
      return SwitchJudgements.NAMES.stream().filter(on::get).toList();
    }

    public SandboxConfig sandboxOrDefault() {
      return sandbox == null ? SandboxConfig.defaults() : sandbox;
    }

    /**
     * How often every running session is looked at; the cadence for one whose harness reports
     * NOTHING.
     */
    public int probeSecondsOrDefault() {
      Integer written = cadence.probeSeconds();
      return written == null ? 600 : written;
    }

    @With
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Models(
        @Nullable List<String> models,
        @Nullable List<Rung> tiers,
        @With(AccessLevel.NONE) @Nullable Map<String, Integer> routes) {}

    @With
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Cadence(
        @Nullable Integer probeSeconds,
        @Nullable String cacheLifetime,
        @Nullable String notesEvery,
        @Nullable String submitWait,
        @Nullable String draftPoll,
        @With(AccessLevel.NONE) @Nullable String commandHang,
        @With(AccessLevel.NONE) @Nullable Integer contextLimit,
        @With(AccessLevel.NONE) @Nullable Integer freshStartCap) {}
  }

  /**
   * Both lists add to what jagt always allows; neither replaces it. {@code allowedDomains} is the
   * whole list of hosts a session reaches, unset: every host; the two switches default on.
   */
  @JsonIgnoreProperties(ignoreUnknown = true)
  @With
  public record SandboxConfig(
      @Nullable Boolean enabled,
      @Nullable List<String> allowWrite,
      @Nullable List<String> excludedCommands,
      @With(AccessLevel.NONE) @Nullable List<String> allowedDomains,
      @With(AccessLevel.NONE) @Nullable Boolean outsideAllowed,
      @With(AccessLevel.NONE) @Nullable Boolean weakNetwork) {

    public static SandboxConfig defaults() {
      return new SandboxConfig(null, null, null, null, null, null);
    }

    public List<String> allowedDomainsOrEvery() {
      return allowedDomains == null
          ? Sandbox.EVERY_DOMAIN
          : allowedDomains.stream().map(String::strip).filter(domain -> !domain.isEmpty()).toList();
    }

    public boolean outsideAllowedOrDefault() {
      return outsideAllowed == null || outsideAllowed;
    }

    public boolean weakNetworkOrDefault() {
      return weakNetwork == null || weakNetwork;
    }

    public boolean enabledOrDefault() {
      return enabled != null && enabled;
    }

    public List<String> allowWriteOrEmpty() {
      return allowWrite == null ? List.of() : allowWrite;
    }

    public List<Path> allowWritePaths(Path home) {
      return allowWriteOrEmpty().stream()
          .map(String::strip)
          .map(entry ->
              "~".equals(entry)
                  ? home
                  : entry.startsWith("~/") ? home.resolve(entry.substring(2)) : Path.of(entry))
          .toList();
    }

    public List<String> excludedCommandsOrEmpty() {
      return excludedCommands == null ? List.of() : excludedCommands;
    }
  }

  /** A checker's options live in its role folder; jagt.yml says only whether it is on. */
  @JsonIgnoreProperties(ignoreUnknown = true)
  @With
  public record RoleConfig(@Nullable Boolean enabled, @Nullable String model) {

    public static RoleConfig defaults() {
      return new RoleConfig(null, null);
    }

    public boolean enabledOrDefault() {
      return enabled != null && enabled;
    }

    public String modelOrInherited() {
      return model == null ? "" : model.strip();
    }
  }

  /**
   * The Master session: judging unless a human turned it off or up to act. {@code brief} is the
   * file saying what it judges — the thing that outlives every session it runs.
   */
  @JsonIgnoreProperties(ignoreUnknown = true)
  @With
  public record ArbiterConfig(
      @Nullable String mode,
      @Nullable String brief,
      @Nullable String model,
      @Nullable List<String> mine,
      @Nullable List<String> withhold) {

    /** Copied from `roles/master/brief.md.dist`, and not versioned. */
    private static final String BRIEF = "roles/master/brief.md";

    public static ArbiterConfig defaults() {
      return new ArbiterConfig(null, null, null, null, null);
    }

    /**
     * Steps and verbs a human keeps for themselves, by name; anything not named here the Master
     * holds in `act`. Unset keeps every step, since the start refuses it and a hand-off nobody
     * named must not reach the Master.
     */
    public List<String> kept() {
      return mine == null ? MasterRight.ids() : mine;
    }

    /**
     * The name this list had before it was written from the human's side; refused rather than
     * ignored.
     */
    public boolean usesTheRetiredName() {
      return withhold != null;
    }

    /**
     * The evidence of a stop on a question the Master holds but did not settle; none where the
     * human keeps the answer or the Master does not act.
     */
    public Optional<String> answerHeldByNoOne(String cause) {
      return may(MasterRight.ANSWER)
          ? Optional.of(MasterRight.ANSWER.keptByNoOne(cause))
          : Optional.empty();
    }

    /** Whether the session may do this, which in any mode but `act` is never. */
    public boolean may(MasterRight right) {
      return profile().may(right);
    }

    /** Whether the Master may post a reply to a person, which `mine` keeps by naming `reply`. */
    public boolean mayReply() {
      return may(MasterRight.REPLY);
    }

    /** Whether the Master may approve the plan that waits on this task, first or later. */
    public boolean mayApprovePlan(TaskState task) {
      return profile().mayApprovePlan(task);
    }

    /** Whether the Master may answer the question waiting on this task, its plan gate closed. */
    public boolean mayAnswerBeforeThePlan(TaskState task) {
      return profile().mayAnswerBeforeThePlan(task);
    }

    /** The file it judges by. Named here so an install that copied the shipped one sets nothing. */
    public String briefOrDefault() {
      return brief == null || brief.isBlank() ? BRIEF : brief;
    }

    /**
     * Blank inherits whatever the agent CLI would have used; reading is the half worth paying for.
     */
    public String modelOrInherited() {
      return model == null || model.isBlank() ? "" : model.strip();
    }

    /** OFF where unset or not a word this machine has: an unreadable setting starts nothing. */
    public MasterMode modeOrDefault() {
      return MasterMode.of(mode).orElse(MasterMode.OFF);
    }

    public boolean running() {
      return modeOrDefault() != MasterMode.OFF;
    }

    public boolean acts() {
      return modeOrDefault() == MasterMode.ACT;
    }

    public Arbiter.Profile profile() {
      return new Arbiter.Profile(
          modeOrDefault(),
          kept().stream()
              .map(word -> word.strip().toLowerCase(Locale.ROOT))
              .collect(java.util.stream.Collectors.toSet()));
    }
  }

  /** The numbers only; {@code AutoReviewCadence} is the policy that reads them. */
  @JsonIgnoreProperties(ignoreUnknown = true)
  @With
  public record AutoReviewConfig(
      @Nullable Boolean enabled,
      @Nullable Integer windowHours,
      @JsonProperty("minIntervalMinutes") @Nullable Integer minMinutes,
      @JsonProperty("maxIntervalMinutes") @Nullable Integer maxMinutes,
      @JsonProperty("waitingMaxIntervalMinutes") @Nullable Integer waitMaxMinutes) {

    public static AutoReviewConfig defaults() {
      return new AutoReviewConfig(null, null, null, null, null);
    }

    public boolean enabledOrDefault() {
      return enabled != null && enabled;
    }

    public int windowHoursOrDefault() {
      return windowHours == null ? 24 : windowHours;
    }

    public int minIntervalMinutesOrDefault() {
      return minMinutes == null ? 10 : minMinutes;
    }

    public int maxIntervalMinutesOrDefault() {
      int min = minIntervalMinutesOrDefault();
      return maxMinutes == null ? Math.max(60, min) : maxMinutes;
    }

    public int waitingMaxIntervalMinutesOrDefault() {
      int max = maxIntervalMinutesOrDefault();
      return waitMaxMinutes == null ? Math.max(60, max) : waitMaxMinutes;
    }
  }

  /**
   * The two ends the tracker drives: work arriving unasked, and a task closing on the stage that
   * says it landed. {@code workflow} names the vocabulary those stages are read in and is bound at
   * STARTUP, unlike everything beside it. Nothing carries a default stage name: no two installs
   * spell their workflow alike, and a guessed one starts work nobody asked for.
   */
  @JsonIgnoreProperties(ignoreUnknown = true)
  @With
  public record TrackerConfig(
      @Nullable String mode,
      @Nullable String workflow,
      @Nullable String assignee,
      @Nullable String startStatus,
      @Nullable String doneStatus,
      @Nullable Integer everyMinutes,
      @Nullable List<String> projects,
      @Nullable String file,
      @With(AccessLevel.NONE) @Nullable String criteriaField,
      @With(AccessLevel.NONE) @Nullable Intake intake,
      @With(AccessLevel.NONE) @Nullable String mcpServer,
      @With(AccessLevel.NONE) @Nullable Screen screen,
      @With(AccessLevel.NONE) @Nullable Map<String, Event> events) {

    private static final String FILE_WORKFLOW = "file";

    public TrackerConfig(
        @Nullable String mode,
        @Nullable String workflow,
        @Nullable String assignee,
        @Nullable String startStatus,
        @Nullable String doneStatus,
        @Nullable Integer everyMinutes) {
      this(
          mode,
          workflow,
          assignee,
          startStatus,
          doneStatus,
          everyMinutes,
          null,
          null,
          null,
          null,
          null,
          null,
          null);
    }

    /** What a ticket may not hold for intake to take it; screens nothing where unset. */
    public TicketScreen screenOrEmpty() {
      return screen == null
          ? TicketScreen.defaults()
          : new TicketScreen(screen.patterns(), screen.attachmentTypes());
    }

    /** Blank where no server is named. */
    public String mcpServerOrBlank() {
      return mcpServer == null ? "" : mcpServer.strip();
    }

    public static TrackerConfig defaults() {
      return new TrackerConfig(null, null, null, null, null, null);
    }

    /** The tracker projects work is taken from; empty takes from every one. */
    public List<String> projectsOrAll() {
      return projects == null
          ? List.of()
          : projects.stream().filter(p -> p != null && !p.isBlank()).map(String::strip).toList();
    }

    /** Blank where acceptance criteria sit in no field of their own. */
    public String criteriaFieldOrBlank() {
      return criteriaField == null ? "" : criteriaField.strip();
    }

    public TrackerMode modeOrOff() {
      return TrackerMode.of(mode).orElse(TrackerMode.OFF);
    }

    public int everyMinutesOrDefault() {
      return everyMinutes == null ? 10 : everyMinutes;
    }

    /** Null where intake is not capped by the human's reviews. */
    public @Nullable Integer maxYours() {
      return intake == null ? null : intake.maxYours();
    }

    /**
     * The keys this mode needs and nobody filled in, so a startup check names them all at once
     * rather than one per restart. A stage only one end reads is asked for only where that end is
     * on.
     */
    public List<String> missing() {
      TrackerMode running = modeOrOff();
      boolean fileTracker = FILE_WORKFLOW.equals(workflow);
      return Stream.of(
              needs("workflow", workflow, true),
              needs("assignee", assignee, running.takes() && !fileTracker),
              needs("startStatus", startStatus, running.takes()),
              needs("doneStatus", doneStatus, running.closes()),
              needs("file", file, fileTracker && running != TrackerMode.OFF))
          .flatMap(Optional::stream)
          .toList();
    }

    private static Optional<String> needs(String key, @Nullable String value, boolean wanted) {
      return wanted && blank(value) ? Optional.of(key) : Optional.empty();
    }

    private static boolean blank(@Nullable String value) {
      return value == null || value.isBlank();
    }

    /** {@code maxYours}: the open tasks waiting on the human past which intake starts none. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Intake(@Nullable Integer maxYours) {}

    /** One event's write: the status to move to, the comment to add, and {@code draft|post}. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Event(
        @Nullable String transition, @Nullable String comment, @Nullable String mode) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Screen(
        @Nullable List<String> refusePatterns,
        @JsonProperty("allowedAttachmentTypes") @Nullable List<String> allowedTypes) {

      List<String> patterns() {
        return refusePatterns == null ? List.of() : refusePatterns;
      }

      List<String> attachmentTypes() {
        return allowedTypes == null ? List.of() : allowedTypes;
      }
    }
  }
}
