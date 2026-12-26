package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Writing;
import dev.jagt.orchestrator.task.plan.Artifact;
import dev.jagt.orchestrator.task.text.AtomicFiles;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * What this task's earlier rounds settled, kept in its worktree so every later reader, after a
 * restart too, starts from it.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MasterDecisions {

  /**
   * Answers over one unchanged tree after which the session could act on none: the approach
   * changes.
   */
  public static final int ANSWERS_PER_TREE = 3;

  /**
   * Answers over one unchanged tree past which the loop is a runaway, the one stop that reaches the
   * human.
   */
  public static final int RUNAWAY = 9;

  /** Past every count above, so folding older entries changes no answer. */
  static final int KEPT = 20;

  /** Newest settled lines quoted; older ones are folded into a count. */
  static final int QUOTED = 40;

  static final String STORED = "master-rounds.json";
  private static final char QUESTION = '\t';

  private final WorktreeChanges changes;

  /**
   * The findings of {@code findings} an earlier round already made, whatever is recorded of this
   * one.
   */
  public synchronized Set<FindingIdentity> repeated(
      TaskState task, long round, List<RoleFinding> findings) {
    return DecisionRounds.seen(DecisionRounds.earlier(DecisionRounds.read(task), round), findings);
  }

  /**
   * Records the round; a round acted on again is counted once. Answers what {@link #repeated} does.
   */
  public synchronized Set<FindingIdentity> returned(
      TaskState task, long round, List<RoleFinding> findings) {
    SettledRounds before = DecisionRounds.read(task);
    List<SettledRound> earlier = DecisionRounds.earlier(before, round);
    Set<FindingIdentity> repeated = DecisionRounds.seen(earlier, findings);
    List<SettledRound> now =
        DecisionRounds.last(
            Stream.concat(
                    earlier.stream(),
                    Stream.of(
                        new SettledRound(
                            round,
                            findings.stream()
                                .filter(RoleFinding::settles)
                                .map(RoleFinding::identity)
                                .toList())))
                .toList());
    DecisionRounds.write(task, before.withRounds(now));
    return repeated;
  }

  /** Whether {@link #returned} recorded this round: a verdict acted on is not pressed again. */
  public synchronized boolean settled(TaskState task, long round) {
    return DecisionRounds.read(task).rounds().stream().anyMatch(then -> then.round() == round);
  }

  public synchronized void answered(TaskState task) {
    changes
        .state(task)
        .ifPresent(tree -> {
          SettledRounds before = DecisionRounds.read(task);
          DecisionRounds.write(
              task,
              before.withAnswers(
                  DecisionRounds.last(
                      Stream.concat(before.answers().stream(), Stream.of(asked(tree, task)))
                          .toList())));
        });
  }

  /**
   * How many answers this question has already had over this tree, none where it changed since the
   * last.
   */
  public int answersOverThisTree(TaskState task) {
    Optional<String> tree = changes.state(task);
    if (tree.isEmpty()) {
      return 0;
    }
    List<String> answers = DecisionRounds.read(task).answers();
    int given = 0;
    for (int i = answers.size() - 1; i >= 0 && treeOf(answers.get(i)).equals(tree.get()); i--) {
      given += answers.get(i).equals(asked(tree.get(), task)) ? 1 : 0;
    }
    return given;
  }

  private static String asked(String tree, TaskState task) {
    return tree + QUESTION + task.standing().askedDigest();
  }

  private static String treeOf(String answer) {
    int question = answer.lastIndexOf(QUESTION);
    return question < 0 ? answer : answer.substring(0, question);
  }

  /** The arbiter re-reads a standing verdict every tick; only a new cause answers true. */
  public synchronized boolean notDue(TaskState task, String cause) {
    SettledRounds before = DecisionRounds.read(task);
    if (before.notDue().equals(cause)) {
      return false;
    }
    DecisionRounds.write(task, before.withNotDue(cause));
    return true;
  }

  public synchronized void shipped(TaskState task) {
    SettledRounds before = DecisionRounds.read(task);
    if (!before.notDue().isEmpty()) {
      DecisionRounds.write(task, before.withNotDue(""));
    }
  }

  public Writing record(TaskState task, String decided) {
    Path file = Path.of(task.placement().worktreePath()).resolve(Artifact.DECISIONS.fileName());
    Optional<Writing.Gone> dropped = JagtJson.gone(file);
    if (dropped.isPresent()) {
      return dropped.get();
    }
    try {
      AtomicFiles.append(file, decided.strip() + "\n");
      return new Writing.Written();
    } catch (IOException unwritable) {
      log.atWarn()
          .setMessage("master decision unrecorded")
          .addKeyValue("file", file)
          .addKeyValue("cause", unwritable.toString())
          .addKeyValue("effect", "the next round may reopen it")
          .log();
      return new Writing.Unwritten(unwritable.toString());
    }
  }

  /** Blank where nothing is settled yet. */
  public String of(TaskState task) {
    Path file = Path.of(task.placement().worktreePath()).resolve(Artifact.DECISIONS.fileName());
    if (!Files.isRegularFile(file)) {
      return "";
    }
    try {
      List<String> lines = Files.readAllLines(file).stream().filter(l -> !l.isBlank()).toList();
      return lines.size() <= QUOTED
          ? String.join("\n", lines).strip()
          : (lines.size() - QUOTED)
              + " older of "
              + lines.size()
              + " settled lines folded\n"
              + String.join("\n", lines.subList(lines.size() - QUOTED, lines.size()));
    } catch (IOException unreadable) {
      log.atWarn()
          .setMessage("master decisions unreadable")
          .addKeyValue("file", file)
          .addKeyValue("cause", unreadable.toString())
          .log();
      return "";
    }
  }
}
