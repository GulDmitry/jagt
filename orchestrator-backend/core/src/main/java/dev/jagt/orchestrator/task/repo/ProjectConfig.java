package dev.jagt.orchestrator.task.repo;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import dev.jagt.orchestrator.task.deploy.ShipConfig;
import dev.jagt.orchestrator.task.stop.RequestLabels;
import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ProjectConfig(
    @JsonUnwrapped Repository repository,
    @JsonUnwrapped Branches branches,
    @JsonUnwrapped CodeHost host,
    @JsonUnwrapped Verify verify,
    @JsonUnwrapped Setup setup) {

  /**
   * The {@code codeHost} value of a repository with no host to open a request on or read a pipeline
   * from.
   */
  public static final String NO_CODE_HOST = "none";

  /** A project declaring no command of its own: the four keys every install has always had. */
  public ProjectConfig(
      String path, String baseBranch, @Nullable String deployBranch, List<String> labels) {
    this(
        new Repository(path, labels, null, List.of(), List.of(), null, null, null),
        new Branches(baseBranch, deployBranch, null, Map.of()),
        CodeHost.defaults(),
        new Verify(List.of(), null, List.of()),
        Setup.NONE);
  }

  public String path() {
    return repository.path();
  }

  public @Nullable String url() {
    return repository.url();
  }

  public boolean hasUrl() {
    return url() != null && !url().isBlank();
  }

  public String localFilesOrPath() {
    String folder = repository.localFiles();
    return folder == null || folder.isBlank() ? path() : folder;
  }

  public ProjectConfig withPath(String path) {
    Repository held = repository;
    return new ProjectConfig(
        new Repository(
            path,
            held.labels(),
            held.about(),
            held.humanPaths(),
            held.protectedPaths(),
            held.url(),
            held.localFiles(),
            held.specs()),
        branches,
        host,
        verify,
        setup);
  }

  public List<String> labels() {
    return repository.labels();
  }

  public @Nullable String about() {
    return repository.about();
  }

  public List<String> humanPaths() {
    return repository.humanPaths();
  }

  public List<String> protectedPaths() {
    return repository.protectedPaths();
  }

  public @Nullable SpecRoot specs() {
    return repository.specs();
  }

  public String baseBranch() {
    return branches.baseBranch();
  }

  public @Nullable String deployBranch() {
    return branches.deployBranch();
  }

  public @Nullable String remote() {
    return branches.remote();
  }

  /**
   * The base branch the first of {@code ticketLabels} naming a marker maps to; null where none
   * does.
   */
  public @Nullable String baseByMarkerOf(List<String> ticketLabels) {
    return ticketLabels.stream()
        .map(branches.baseByMarker()::get)
        .filter(base -> base != null && !base.isBlank())
        .findFirst()
        .orElse(null);
  }

  public @Nullable String codeHost() {
    return host.kind();
  }

  public @Nullable String codeHostMcpServer() {
    return host.mcpServer();
  }

  public List<String> verifyCommand() {
    return verify.command();
  }

  public @Nullable Integer verifyMinutes() {
    return verify.minutes();
  }

  public List<String> requiredChecks() {
    return verify.requiredChecks();
  }

  public List<String> reportTemplate() {
    return verify.reportTemplate();
  }

  /**
   * What a router is told this repository is; its path where nobody wrote a line, the name carrying
   * most.
   */
  public String aboutOrPath() {
    String about = about();
    return about == null || about.isBlank() ? String.valueOf(path()) : about;
  }

  public Duration verifyTimeoutOrDefault() {
    return minutesOrDefault(verifyMinutes());
  }

  public List<String> setupCommand() {
    return setup.command();
  }

  public List<CredentialCheck> credentialChecks() {
    return setup.credentialChecks();
  }

  public List<String> companions() {
    return setup.companions();
  }

  public @Nullable String approvedDesign() {
    return setup.approvedDesign();
  }

  /**
   * A pattern that does not compile throws: a start refuses it, so only a live edit reaches here.
   */
  public boolean approvesDesignOf(List<String> ticketLabels) {
    String pattern = approvedDesign();
    if (pattern == null || pattern.isBlank()) {
      return false;
    }
    Pattern approved = Pattern.compile(pattern);
    return ticketLabels.stream().anyMatch(label -> approved.matcher(label).matches());
  }

  public List<String> installCommand() {
    return setup.install().installCommand();
  }

  public List<String> installFolders() {
    return setup.install().installFolders();
  }

  public Duration setupTimeoutOrDefault() {
    return minutesOrDefault(setup.minutes());
  }

  private static Duration minutesOrDefault(@Nullable Integer minutes) {
    return Duration.ofMinutes(minutes == null || minutes <= 0 ? 20 : minutes);
  }

  /** Repository paths, as globs, whose change only a human takes further. */
  public Remote gitRemote() {
    return Remote.of(remote());
  }

  /** The base branch as a LOCAL name, which is the form every other branch here is written in. */
  public String baseBranchName() {
    return gitRemote().branchOf(baseBranch());
  }

  /**
   * A deploy would merge into the branch tasks are cut from, which is the one write jagt must never
   * make.
   */
  public boolean deploysIntoTheBaseBranch() {
    String deploy = gitRemote().branchOf(deployBranch());
    return !deploy.isEmpty() && deploy.equals(baseBranchName());
  }

  /**
   * {@code about}: one line saying what this repository IS, for placing an item no label places;
   * blank = its path. {@code url}: cloned into the data folder where {@code path} is blank or
   * missing. {@code localFiles}: the folder {@code worktree.copyGlobs} copies from; blank = its
   * path. {@code specs}: where the repository's behaviour is recorded as specs; null = in itself,
   * where the spec tool looks by default. {@code protectedPaths}: globs of repository paths no
   * session changes.
   */
  @JsonInclude(JsonInclude.Include.NON_EMPTY)
  public record Repository(
      String path,
      List<String> labels,
      @Nullable String about,
      List<String> humanPaths,
      List<String> protectedPaths,
      @Nullable String url,
      @Nullable String localFiles,
      @Nullable SpecRoot specs) {

    public Repository {
      labels = labels == null ? List.of() : List.copyOf(labels);
      humanPaths = humanPaths == null ? List.of() : List.copyOf(humanPaths);
      protectedPaths = protectedPaths == null ? List.of() : List.copyOf(protectedPaths);
    }
  }

  /**
   * {@code path}: the specs folder, relative to the root of the repository holding it; blank = the
   * spec tool's own. {@code project}: the project whose repository holds it; blank = this one.
   * {@code covers}: globs of this repository's paths the specs describe; none = every path.
   */
  @JsonInclude(JsonInclude.Include.NON_EMPTY)
  public record SpecRoot(@Nullable String path, @Nullable String project, List<String> covers) {

    public SpecRoot {
      covers = covers == null ? List.of() : List.copyOf(covers);
    }
  }

  /**
   * {@code remote}: the remote branches are shared through; blank is origin, none a repository kept
   * on this machine. {@code baseByMarker}: a ticket label to the base branch a task carrying it is
   * cut from, none by default. {@code ship}: who pushes the task's branch and opens its request.
   */
  @JsonInclude(JsonInclude.Include.NON_EMPTY)
  public record Branches(
      String baseBranch,
      @Nullable String deployBranch,
      @Nullable String remote,
      Map<String, String> baseByMarker,
      @Nullable ShipConfig ship) {

    public Branches {
      baseByMarker =
          baseByMarker == null
              ? Map.of()
              : Collections.unmodifiableMap(new LinkedHashMap<>(baseByMarker));
    }

    public Branches(
        String baseBranch,
        @Nullable String deployBranch,
        @Nullable String remote,
        Map<String, String> baseByMarker) {
      this(baseBranch, deployBranch, remote, baseByMarker, null);
    }

    public boolean shipsByJagt() {
      return ship != null && ShipConfig.JAGT.equals(ship.by());
    }

    public @Nullable String shipTemplate() {
      return ship == null ? null : ship.template();
    }
  }

  @JsonInclude(JsonInclude.Include.NON_EMPTY)
  public record CodeHost(
      @JsonProperty("codeHost") @Nullable String kind,
      @JsonUnwrapped Naming naming,
      List<String> pipelineCommand,
      List<String> retryCommand,
      List<String> loginCommand,
      @JsonUnwrapped Writes writes,
      List<String> notesCommand,
      @JsonUnwrapped Review review) {

    public static CodeHost defaults() {
      return new CodeHost(
          null, Naming.NONE, List.of(), List.of(), List.of(), Writes.NONE, List.of(), Review.NONE);
    }

    public @Nullable String name() {
      return naming.name();
    }

    public @Nullable String mcpServer() {
      return naming.mcpServer();
    }

    public CodeHost {
      naming = naming == null ? Naming.NONE : naming;
      review = review == null ? Review.NONE : review;
      notesCommand = notesCommand == null ? List.of() : List.copyOf(notesCommand);
      pipelineCommand = pipelineCommand == null ? List.of() : List.copyOf(pipelineCommand);
      retryCommand = retryCommand == null ? List.of() : List.copyOf(retryCommand);
      loginCommand = loginCommand == null ? List.of() : List.copyOf(loginCommand);
      writes = writes == null ? Writes.NONE : writes;
    }
  }

  /**
   * What jagt writes on a request: {@code closeCommand} closes it, {@code codeHost: command} only;
   * {@code requestLabels} names the labels set on it per event, none by default.
   */
  @JsonInclude(JsonInclude.Include.NON_EMPTY)
  public record Writes(List<String> closeCommand, RequestLabels requestLabels) {

    public static final Writes NONE = new Writes(List.of(), RequestLabels.NONE);

    public Writes {
      closeCommand = closeCommand == null ? List.of() : List.copyOf(closeCommand);
      requestLabels = requestLabels == null ? RequestLabels.NONE : requestLabels;
    }
  }

  /**
   * What names the host: {@code codeHostName} where the remote does not give it, and {@code
   * codeHostMcpServer} the server the agent CLI lists for the code host's connector.
   */
  @JsonInclude(JsonInclude.Include.NON_EMPTY)
  public record Naming(
      @JsonProperty("codeHostName") @Nullable String name,
      @JsonProperty("codeHostMcpServer") @Nullable String mcpServer) {

    public static final Naming NONE = new Naming(null, null);
  }

  /**
   * {@code codeHost: command} only: three commands printing what the port reads of a request,
   * {@code awaitingCommand} the open requests awaiting review as JSON, {@code changeCommand} a
   * request's change as JSON, {@code postCommand} posting a note; {@code reviewBots} the accounts
   * of the project that are bots, beside the host's own word.
   */
  @JsonInclude(JsonInclude.Include.NON_EMPTY)
  public record Review(
      List<String> awaitingCommand,
      List<String> changeCommand,
      List<String> postCommand,
      List<String> reviewBots) {

    public static final Review NONE = new Review(List.of(), List.of(), List.of(), List.of());

    public Review {
      awaitingCommand = awaitingCommand == null ? List.of() : List.copyOf(awaitingCommand);
      changeCommand = changeCommand == null ? List.of() : List.copyOf(changeCommand);
      postCommand = postCommand == null ? List.of() : List.copyOf(postCommand);
      reviewBots = reviewBots == null ? List.of() : List.copyOf(reviewBots);
    }
  }

  /**
   * {@code command}: run in the worktree before a hand-back reaches a human, empty = nothing;
   * {@code minutes}: null, zero or negative = 20; {@code requiredChecks}: names a verify run must
   * leave output of, empty = none; {@code reportTemplate}: the sections a hand-back report carries,
   * empty = today's report.
   */
  @JsonInclude(JsonInclude.Include.NON_EMPTY)
  public record Verify(
      @JsonProperty("verifyCommand") List<String> command,
      @JsonProperty("verifyMinutes") @Nullable Integer minutes,
      @JsonProperty("requiredChecks") List<String> requiredChecks,
      @JsonProperty("reportTemplate") List<String> reportTemplate) {

    public Verify {
      command = command == null ? List.of() : List.copyOf(command);
      requiredChecks = named(requiredChecks);
      reportTemplate = named(reportTemplate);
    }

    public Verify(List<String> command, @Nullable Integer minutes, List<String> requiredChecks) {
      this(command, minutes, requiredChecks, List.of());
    }

    private static List<String> named(@Nullable List<String> names) {
      return names == null ? List.of() : names.stream().filter(name -> !name.isBlank()).toList();
    }
  }

  /**
   * {@code command}: run once in every new worktree of the project before its session starts, empty
   * = nothing; {@code minutes}: null, zero or negative = 20. {@code credentialChecks}: read before
   * a session of the project starts. {@code companions}: the projects every task started on this
   * one also works in. {@code approvedDesign}: a regular expression a ticket label matches in full
   * where the ticket's design is approved, so its task starts with no plan gate; blank = none.
   * {@code install}: the dependencies the project's own checkout holds for every new worktree.
   * {@code teardownCommand}: run in a task's worktree before it is removed, within {@code minutes},
   * empty = nothing. {@code reproduce}: a bug task of the project reports whether it reproduced
   * before any code; null = off.
   */
  @JsonInclude(JsonInclude.Include.NON_EMPTY)
  public record Setup(
      @JsonProperty("setupCommand") List<String> command,
      @JsonProperty("setupMinutes") @Nullable Integer minutes,
      List<CredentialCheck> credentialChecks,
      List<String> companions,
      @Nullable String approvedDesign,
      @JsonUnwrapped Dependencies install,
      List<String> teardownCommand,
      @Nullable Boolean reproduce) {

    public static final Setup NONE =
        new Setup(List.of(), null, List.of(), List.of(), null, Dependencies.NONE, List.of(), null);

    public Setup {
      install = install == null ? Dependencies.NONE : install;
      teardownCommand = teardownCommand == null ? List.of() : List.copyOf(teardownCommand);
      command = command == null ? List.of() : List.copyOf(command);
      credentialChecks = credentialChecks == null ? List.of() : List.copyOf(credentialChecks);
      companions = companions == null ? List.of() : List.copyOf(companions);
    }

    public boolean reproduces() {
      return Boolean.TRUE.equals(reproduce);
    }

    /**
     * {@code installCommand}: run in the project's own checkout once per move of the base branch,
     * within the setup minutes, empty = nothing; {@code installFolders}: the folders it fills,
     * cloned into every new worktree.
     */
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    public record Dependencies(List<String> installCommand, List<String> installFolders) {

      public static final Dependencies NONE = new Dependencies(List.of(), List.of());

      public Dependencies {
        installCommand = installCommand == null ? List.of() : List.copyOf(installCommand);
        installFolders = installFolders == null ? List.of() : List.copyOf(installFolders);
      }
    }
  }

  /**
   * A read-only {@code command} whose exit code says whether a credential works; {@code renewedBy}
   * says what renews it.
   */
  @JsonInclude(JsonInclude.Include.NON_EMPTY)
  public record CredentialCheck(String name, List<String> command, String renewedBy) {

    public CredentialCheck {
      command = command == null ? List.of() : List.copyOf(command);
      renewedBy = renewedBy == null ? "" : renewedBy;
    }
  }
}
