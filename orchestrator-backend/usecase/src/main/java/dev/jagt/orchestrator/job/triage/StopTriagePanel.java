package dev.jagt.orchestrator.job.triage;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.role.RoleFiles;
import dev.jagt.orchestrator.port.assistant.RoundReviewer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.service.master.ChargedReviews;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.stop.StopTriage;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class StopTriagePanel {

  private static final Pattern ISSUE =
      Pattern.compile("(session|master|case|jagt|none):\\s*(\\S.*)", Pattern.CASE_INSENSITIVE);
  private static final Pattern FAMILY = Pattern.compile("[A-M]");

  private final ChargedReviews reviews;
  private final OrchestratorPaths paths;

  /** Throws {@link StopTriageFailed} naming why nothing usable came back. */
  public StopTriage read(String taskId, TaskState task, Trail trail, String model) {
    TaskStop stop = task.work().stop();
    String brief = new RoleFiles(paths, "triage").text();
    if (stop == null) {
      throw new StopTriageFailed("the task is not stopped");
    }
    if (brief.isBlank()) {
      throw new StopTriageFailed("the triage brief is unreadable");
    }
    List<Path> worktrees = task.repos().stream().map(TaskRepo::worktreePath).map(Path::of).toList();
    Judgement judged =
        reviews.review(
            taskId,
            new RoundReviewer.Round(
                "",
                prompt(taskId, stop, trail, brief),
                worktrees,
                model,
                RoundReviewer.Round.Reader.CHECKER,
                AssistantCallKind.STOP_TRIAGE));
    if (!judged.failure().isBlank()) {
      throw new StopTriageFailed(judged.failure());
    }
    if (judged.findings().isEmpty()) {
      throw new StopTriageFailed("the read named no finding");
    }
    return mapped(judged);
  }

  private static StopTriage mapped(Judgement judged) {
    Finding finding = judged.findings().getFirst();
    Matcher said = ISSUE.matcher(finding.issue().strip().lines().findFirst().orElse("").strip());
    if (!said.matches()) {
      throw new StopTriageFailed("the finding names no who: " + finding.issue());
    }
    String letter = finding.pattern().strip().toUpperCase(Locale.ROOT);
    return new StopTriage(
        StopTriage.Who.valueOf(said.group(1).toUpperCase(Locale.ROOT)),
        said.group(2),
        FAMILY.matcher(letter).matches() ? letter : StopTriage.UNKNOWN_FAMILY,
        judged.verdict() == RoundReviewer.Verdict.READY
            ? StopTriage.Lift.SAFE
            : StopTriage.Lift.UNSAFE,
        judged.premises().stream()
            .map(RoundReviewer.Premise::claim)
            .reduce((first, second) -> first + "; " + second)
            .orElse(""),
        "");
  }

  static String prompt(String taskId, TaskStop stop, Trail trail, String brief) {
    return "<role>You triage task "
        + taskId
        + ", which jagt stopped for its human. You read and change nothing.</role>\n"
        + "<stop>\ntrigger: "
        + stop.trigger()
        + "\nreason: "
        + stop.trigger().reason()
        + "\nevidence: "
        + stop.evidence()
        + "\nadvice to the human: "
        + stop.trigger().next()
        + "\n</stop>\n"
        + "<trail>\n"
        + trail.excerpt()
        + "\n</trail>\n"
        + "<commits>\n"
        + trail.commits()
        + "\n</commits>\n"
        + "The brief you read by:\n<brief>\n"
        + brief
        + "\n</brief>\n"
        + "Run no build and no test. Respond directly, no preamble.";
  }

  /** What the stop's reader is shown beside the stop itself. */
  public record Trail(String excerpt, String commits) {

    private static final int STEPS = 12;

    /** Its last steps and rounds as the task recorded them; the reader reads the commits. */
    public static Trail of(TaskState task) {
      List<String> lines = new ArrayList<>();
      task.standing().history().stream()
          .skip(Math.max(0, task.standing().history().size() - STEPS))
          .forEach(step ->
              lines.add(
                  Instant.ofEpochMilli(step.at())
                      + " "
                      + step.status()
                      + (step.origin() == null ? "" : " by " + step.origin())
                      + (step.why() == null ? "" : ": " + step.why())));
      task.round()
          .trailOrNone()
          .rounds()
          .forEach(round ->
              lines.add(
                  Instant.ofEpochMilli(round.at())
                      + " round, threads "
                      + round.threads()
                      + (round.failing().isBlank() ? "" : ", failing " + round.failing())));
      String worktrees =
          task.repos().stream().map(TaskRepo::worktreePath).filter(Objects::nonNull).toList()
              + ", base "
              + task.ticket().baseBranchOr("the base branch");
      return new Trail(
          String.join("\n", lines),
          "Read them with read-only git in plain words: the commits ahead of the base, in "
              + worktrees);
    }
  }
}
