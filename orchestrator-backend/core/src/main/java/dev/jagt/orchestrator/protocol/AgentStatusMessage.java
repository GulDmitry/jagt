package dev.jagt.orchestrator.protocol;

import static dev.jagt.orchestrator.protocol.WireValues.absent;
import static dev.jagt.orchestrator.protocol.WireValues.webLink;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import dev.jagt.orchestrator.flow.ReportLandings;
import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.protocol.Schema.Need;
import dev.jagt.orchestrator.protocol.message.Message;
import dev.jagt.orchestrator.protocol.plan.SwitchJudgements;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.With;
import org.jspecify.annotations.Nullable;

/**
 * What a session says about its own task, as it arrives on the wire. Raw strings: a value out of
 * its enum is a VIOLATION to report back, not an exception on the way in.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AgentStatusMessage(
    @Nullable String status,
    @Nullable String message,
    @With @Nullable String outcome,
    @With @JsonUnwrapped Request request,
    @Nullable String taskId,
    @JsonUnwrapped Blocked blocked,
    @Nullable String why,
    Map<String, String> switches)
    implements Message {

  /** The wire spelling of what a report means; absent is progress. */
  public static final Set<String> OUTCOMES =
      Set.of("progress", "question", "permission", "no_changes", "no_plan", "wait");

  private static final Pattern URL = Pattern.compile("https?://\\S+");

  private static final List<TaskStatus> OFFERED =
      java.util.Arrays.stream(TaskStatus.values()).filter(ReportLandings::reportable).toList();

  /**
   * The form a caller is given, beside the rules it is judged by: one declaration, never two that
   * drift.
   */
  public static final Schema SCHEMA =
      Schema.of(
              "Report the task's status to jagt when it changes. MUST be called with"
                  + " outcome=question BEFORE any question to the human: an interactive choice in"
                  + " your own window reaches nobody, this call alone puts it on their board.")
          .choice("status", OFFERED, Need.REQUIRED, null)
          .choice(
              "outcome",
              OUTCOMES,
              Need.OPTIONAL,
              "What this report says, in jagt's words: `question` = you STOPPED and need the"
                  + " human (the message is the question), `permission` = the same, stopped on a"
                  + " call your CLI denied that only the human grants (the message names it),"
                  + " `no_changes` = a review round edited no code (every comment handled, or"
                  + " pushed back on), `progress` = anything else; no_changes over an edited"
                  + " worktree is recorded as a round with a diff. `no_plan` = autoplan only,"
                  + " status IN_PROGRESS: the task meets none of its criteria, so no plan comes"
                  + " first (the message is the reason). `wait` = status IN_PROGRESS: a dependency"
                  + " you need is down and nothing here can bring it up (the message names it and"
                  + " how to probe it).")
          .text(
              "reviewRequestUrl",
              "The review request this report is about. Required with CI_POLLING (jagt"
                  + " links it, and the board is where the human follows it).")
          .pairs(
              "reviewRequests",
              "One request URL per project key, for a task spanning several repositories:"
                  + " {\"<project>\": \"<url>\"}. Give it instead of reviewRequestUrl and name"
                  + " EVERY repository you opened one in — it is still one round.",
              List.of(
                  Map.of(
                      "api",
                      "https://host/api/-/merge_requests/7",
                      "web",
                      "https://host/web/-/merge_requests/3")))
          .text(
              "message",
              "For the HUMAN, 10 words MAX (one narrow dashboard line; longer is truncated)."
                  + " No marker words: the outcome field says what the report means.")
          .text(
              "needsProject",
              "With outcome=question only: the key of the configured project (your briefing's)"
                  + " whose repository this task needs and lacks. jagt adds it to the task on a"
                  + " human's or the arbiter's word; the message says why.")
          .pairs(
              "reportSections",
              "With REVIEW_PENDING where your briefing names a report template: one text per"
                  + " section name, {\"<section>\": \"<text>\"}. The request's description is"
                  + " written from them.",
              List.of(Map.of("Behaviour", "what changed for the user", "Risks", "none known")))
          .texts(
              "unverified",
              Need.OPTIONAL,
              "Checks nobody ran before you shipped, one name each; `[]` clears. A green"
                  + " pipeline or the human ends the hold on the deploy.")
          .text("taskId", "Task id or alias; your own task when left out.")
          .text(
              "part",
              "Only a session opened for one part of a plan: the part's id, given with every"
                  + " hand-back so that part ends and the task moves on once all parts ended.")
          .pairs(
              SwitchJudgements.FIELD,
              SwitchJudgements.DESCRIBES,
              List.of(Map.of("visualize", "no — config-only change, nothing to draw")))
          .field(WhySentence.FIELD, "string", Need.REQUIRED, WhySentence.DESCRIBES);

  /** The form a caller whose open step takes {@code allowed} is given; empty narrows nothing. */
  public static Schema schemaFor(Map<TaskStatus, Set<AgentReport>> allowed) {
    if (allowed.isEmpty()) {
      return SCHEMA;
    }
    Set<String> outcomes =
        allowed.values().stream()
            .flatMap(Set::stream)
            .flatMap(OutcomeWords::of)
            .collect(Collectors.toSet());
    return SchemaNarrowing.of(
        SchemaNarrowing.of(SCHEMA, "status", allowed.keySet()), "outcome", outcomes);
  }

  public AgentStatusMessage {
    // Blank is absent: a field the sender left as "" must read the same as one it left out.
    status = absent(status);
    message = absent(message);
    outcome = absent(outcome);
    request = request == null ? new Request(null, Map.of()) : request;
    taskId = absent(taskId);
    blocked = blocked == null ? Blocked.none() : blocked;
    why = absent(why);
    switches = switches == null ? Map.of() : Map.copyOf(switches);
  }

  /** The five-field form, for jagt's own reports, which name no task of someone else's. */
  public AgentStatusMessage(
      @Nullable String status,
      @Nullable String message,
      @Nullable String outcome,
      @Nullable String reviewRequestUrl,
      Map<String, String> reviewRequests) {
    this(
        status,
        message,
        outcome,
        new Request(reviewRequestUrl, reviewRequests),
        null,
        Blocked.none(),
        null,
        Map.of());
  }

  public static AgentStatusMessage of(@Nullable String status, @Nullable String message) {
    return new AgentStatusMessage(
        status, message, null, new Request(null, Map.of()), null, Blocked.none(), null, Map.of());
  }

  /**
   * Every violation at once, field rules and consistency rules together: a sender told about one
   * error at a time fixes them one call at a time.
   */
  @Override
  public List<Violation> violations(MessageContext context) {
    List<Violation> found = new ArrayList<>();
    WhySentence.violation(why).ifPresent(found::add);
    boolean owes = context.firstReport() || StageStatuses.holdsPlan(parsedStatus());
    found.addAll(SwitchJudgements.violations(switches, owes ? context.switchesOn() : List.of()));
    if (StageStatuses.holdsPlan(parsedStatus())
        && SwitchJudgements.normalised(switches).getOrDefault("visualize", "").startsWith("yes")) {
      String problem = context.visualProblem().get();
      if (!problem.isEmpty()) {
        found.add(new Violation(SwitchJudgements.FIELD, problem));
      }
    }
    found.addAll(reportViolations(context));
    outsideAllowed(context).ifPresent(found::add);
    return List.copyOf(found);
  }

  private Optional<Violation> outsideAllowed(MessageContext context) {
    TaskStatus reported = parsedStatus();
    AgentReport claimed = OutcomeWords.claimed(outcome);
    if (reported == null || context.allows(reported, claimed)) {
      return Optional.empty();
    }
    String takes =
        new TreeMap<>(context.allowed())
            .entrySet().stream()
                .map(entry ->
                    entry.getKey() + " with outcome " + OutcomeWords.spelledAll(entry.getValue()))
                .collect(Collectors.joining("; "));
    return Optional.of(
        new Violation(
            "status",
            "a reply the open step takes, not "
                + reported
                + " with outcome "
                + OutcomeWords.spelled(claimed)
                + "; it takes "
                + takes));
  }

  /**
   * Every rule but the sender's reason and switch judgements, which a report jagt writes for itself
   * does not give. {@code projectsOnTask} empty means the task is unknown, which is a different
   * refusal and not this one's to make.
   */
  public List<Violation> reportViolations(MessageContext context) {
    List<Violation> found = new ArrayList<>(statusViolations());
    found.addAll(planViolations(context));
    found.addAll(waitViolations(context));
    found.addAll(linkViolations(context.projectsOnTask()));
    needsProjectViolation(context).ifPresent(found::add);
    ReportSections.violation(parsedStatus(), request.reportSections(), context.reportTemplate())
        .ifPresent(found::add);
    return List.copyOf(found);
  }

  private List<Violation> statusViolations() {
    List<Violation> found = new ArrayList<>();
    if (status == null) {
      found.add(new Violation("status", "required, one of " + OFFERED));
    } else if (!OFFERED.contains(parsedStatus())) {
      found.add(new Violation("status", "one of " + OFFERED));
    }
    if (outcome != null && !OUTCOMES.contains(OutcomeWords.normalised(outcome))) {
      found.add(new Violation("outcome", "one of " + OUTCOMES + ", or left out"));
    }
    emptyQuestion().ifPresent(found::add);
    return found;
  }

  private List<Violation> planViolations(MessageContext context) {
    List<Violation> found = new ArrayList<>();
    if (noPlan() && context.planRequired()) {
      found.add(
          new Violation(
              "outcome",
              "not no_plan: this task was opened in plan mode, so its plan comes first"));
    }
    if (noPlan() && !StageStatuses.inProgress(parsedStatus())) {
      found.add(new Violation("status", "IN_PROGRESS with no_plan"));
    }
    return found;
  }

  private List<Violation> linkViolations(List<String> projectsOnTask) {
    List<Violation> found = new ArrayList<>();
    if (!request.reviewRequests().isEmpty() && request.reviewRequestUrl() != null) {
      found.add(
          new Violation("reviewRequests", "given instead of reviewRequestUrl, never beside it"));
    }
    notWebLinks()
        .forEach(link ->
            found.add(
                new Violation(
                    "reviewRequestUrl", "an http(s) link the human can open, not " + link)));
    if (StageStatuses.pollingCi(parsedStatus()) && link(projectsOnTask) == null) {
      found.add(
          new Violation(
              "reviewRequestUrl",
              "required with CI_POLLING: the board is where the human follows the round"));
    }
    unknownProjects(projectsOnTask)
        .forEach(key ->
            found.add(
                new Violation(
                    "reviewRequests",
                    "project '"
                        + key
                        + "' is not on this task; its projects are "
                        + projectsOnTask)));
    return found;
  }

  private List<Violation> waitViolations(MessageContext context) {
    if (!waits()) {
      return List.of();
    }
    List<Violation> found = new ArrayList<>();
    if (context.waitsRefused()) {
      found.add(new Violation("outcome", "not wait: jagt waits for nothing here"));
    }
    if (!StageStatuses.inProgress(parsedStatus())) {
      found.add(new Violation("status", "IN_PROGRESS with wait"));
    }
    if (message == null) {
      found.add(new Violation("message", "required with wait: what is down and how to probe it"));
    }
    return found;
  }

  private Optional<Violation> emptyQuestion() {
    return OutcomeWords.claimed(outcome) == AgentReport.QUESTION && message == null
        ? Optional.of(new Violation("message", "required with question: the question itself"))
        : Optional.empty();
  }

  private Optional<Violation> needsProjectViolation(MessageContext context) {
    String needsProject = blocked.needsProject();
    if (needsProject == null) {
      return Optional.empty();
    }
    if (outcome == null || !"question".equals(OutcomeWords.normalised(outcome))) {
      return Optional.of(new Violation("needsProject", "only with outcome=question"));
    }
    if (context.projectsOnTask().contains(needsProject)) {
      return Optional.of(
          new Violation(
              "needsProject",
              "project '"
                  + needsProject
                  + "' is already on this task; its projects are "
                  + context.projectsOnTask()));
    }
    if (!context.configProjects().isEmpty() && !context.configProjects().contains(needsProject)) {
      return Optional.of(
          new Violation(
              "needsProject",
              "project '"
                  + needsProject
                  + "' is not configured; the"
                  + " projects are "
                  + context.configProjects()));
    }
    return Optional.empty();
  }

  /**
   * The message in jagt's own types, or empty when it broke a rule. {@code projectsOnTask} is the
   * task's repositories, primary first, since which link a human follows first is the session's own
   * repository.
   */
  public Optional<Reported> accepted(MessageContext context) {
    if (!reportViolations(context).isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(
        new Reported(
            Objects.requireNonNull(parsedStatus()),
            OutcomeWords.claimed(outcome),
            message,
            link(context.projectsOnTask()),
            request.reviewRequests(),
            noPlan(),
            blocked,
            SwitchJudgements.normalised(switches)));
  }

  /** Whether the report says the session waits on a dependency that is down. */
  public boolean waits() {
    return outcome != null && "wait".equals(OutcomeWords.normalised(outcome));
  }

  private boolean noPlan() {
    return outcome != null && "no_plan".equals(OutcomeWords.normalised(outcome));
  }

  /** The status this message names, or null when it names none this machine has. */
  public @Nullable TaskStatus parsedStatus() {
    if (status == null || status.isBlank()) {
      return null;
    }
    try {
      return TaskStatus.valueOf(status.strip().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException _) {
      return null;
    }
  }

  /**
   * The request this report is about, wherever it was written: the named field, the map, or the
   * message.
   */
  private @Nullable String link(List<String> projectsOnTask) {
    Map<String, String> reviewRequests = request.reviewRequests();
    String reviewRequestUrl = request.reviewRequestUrl();
    if (!reviewRequests.isEmpty()) {
      return projectsOnTask.stream()
          .filter(reviewRequests::containsKey)
          .findFirst()
          .map(reviewRequests::get)
          .orElseGet(() -> new ArrayList<>(reviewRequests.values()).getFirst());
    }
    if (reviewRequestUrl != null && !reviewRequestUrl.isBlank()) {
      return reviewRequestUrl.strip();
    }
    var matcher = URL.matcher(message == null ? "" : message);
    return matcher.find() ? matcher.group() : null;
  }

  private List<String> notWebLinks() {
    List<String> links = new ArrayList<>(request.reviewRequests().values());
    String reviewRequestUrl = request.reviewRequestUrl();
    if (reviewRequestUrl != null && !reviewRequestUrl.isBlank()) {
      links.add(reviewRequestUrl.strip());
    }
    return links.stream().filter(link -> !webLink(link)).toList();
  }

  private List<String> unknownProjects(List<String> projectsOnTask) {
    return projectsOnTask.isEmpty()
        ? List.of()
        : request.reviewRequests().keySet().stream()
            .filter(key -> !projectsOnTask.contains(key))
            .toList();
  }

  /**
   * {@code reportSections}: section name to text, what the request's description is written from.
   */
  @With
  public record Request(
      @Nullable String reviewRequestUrl,
      Map<String, String> reviewRequests,
      @With(AccessLevel.NONE) @JsonInclude(JsonInclude.Include.NON_NULL) @Nullable String part,
      @With(AccessLevel.NONE) @JsonInclude(JsonInclude.Include.NON_EMPTY)
          Map<String, String> reportSections) {

    public Request {
      part = absent(part);
      reviewRequestUrl = absent(reviewRequestUrl);
      reviewRequests = ordered(reviewRequests);
      reportSections = ordered(reportSections);
    }

    public Request(@Nullable String reviewRequestUrl, Map<String, String> reviewRequests) {
      this(reviewRequestUrl, reviewRequests, null, Map.of());
    }

    private static Map<String, String> ordered(@Nullable Map<String, String> map) {
      return map == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(map));
    }
  }
}
