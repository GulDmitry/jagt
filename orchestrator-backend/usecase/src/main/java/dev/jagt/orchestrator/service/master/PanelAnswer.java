package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.port.assistant.RoundReviewer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** The session's question decided as the human would. */
@Service
@RequiredArgsConstructor
public class PanelAnswer {

  private final ChargedReviews reviews;
  private final MasterBriefs briefs;
  private final RoundSources sources;

  public QuestionAnswer answer(
      String taskId,
      TaskState task,
      String question,
      ConfigFile.ArbiterConfig config,
      boolean stuck) {
    return ask(taskId, task, question, config, stuck, Optional.empty());
  }

  /** As {@link #answer}, after a press no case allows: told the moves its cases allow. */
  public QuestionAnswer answerAgain(
      String taskId,
      TaskState task,
      String question,
      ConfigFile.ArbiterConfig config,
      PanelRefused refused) {
    return ask(taskId, task, question, config, refused.stuck(), Optional.of(refused.allowed()));
  }

  private QuestionAnswer ask(
      String taskId,
      TaskState task,
      String question,
      ConfigFile.ArbiterConfig config,
      boolean stuck,
      Optional<List<String>> allowed) {
    Optional<String> brief = briefs.master(taskId, config);
    if (brief.isEmpty()) {
      return new PanelUndecided("the master brief could not be read");
    }
    Optional<QuotedRound> read = sources.quotes().question(task);
    if (read.isEmpty()) {
      return new PanelUndecided("what the human typed could not be read");
    }
    List<NamedTickets.Fact> tracker = sources.quotes().named(taskId, question);
    Optional<NamedTickets.Fact> unread = tracker.stream().filter(fact -> !fact.read()).findFirst();
    if (unread.isPresent()) {
      return new PanelUndecided("the tracker could not say about " + unread.get().key());
    }
    Judgement judged =
        reviews.review(
            taskId,
            new RoundReviewer.Round(
                "",
                MasterPrompts.answerPrompt(
                    taskId,
                    task,
                    new PanelBriefs(brief.get(), briefs.author()),
                    new PanelAsked(
                        question,
                        read.get().decided(),
                        read.get().said(),
                        tracker.stream().map(NamedTickets.Fact::line).toList(),
                        stuck,
                        allowed),
                    reviews.loadsMcpServer()),
                RoundSources.worktrees(task),
                config.modelOrInherited(),
                RoundReviewer.Round.Reader.DECIDER,
                AssistantCallKind.MASTER_ANSWER));
    if (!judged.failure().isBlank()) {
      return new PanelUndecided(judged.failure());
    }
    if (judged.findings().isEmpty()) {
      return new PanelUndecided("the read returned no findings");
    }
    return new PanelDecision(
        judged.findings().stream()
            .map(f -> OneLine.of(f.issue()))
            .collect(Collectors.joining("\n")),
        judged.newTask().strip(),
        judged.press());
  }
}
