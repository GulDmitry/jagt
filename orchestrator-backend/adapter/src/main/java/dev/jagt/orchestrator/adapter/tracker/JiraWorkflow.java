package dev.jagt.orchestrator.adapter.tracker;

import dev.jagt.orchestrator.port.TrackerWorkflow;
import dev.jagt.orchestrator.service.ConfigFile.TrackerConfig;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.text.Outside;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import dev.jagt.orchestrator.task.ticket.TrackerWrite;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Jira's workflow, in Jira's own words: JQL is what makes the search a query rather than a
 * description, and the stage names come from the install, no two Jira projects agreeing on how they
 * spell a stage.
 */
@Component
@ConditionalOnProperty(name = "orchestrator.tracker.workflow", havingValue = JiraWorkflow.ID)
@RequiredArgsConstructor
public class JiraWorkflow implements TrackerWorkflow {

  static final String ID = "jira";

  private static final Pattern ITEM_KEY = Pattern.compile("[A-Za-z][A-Za-z0-9]*-[0-9]+");

  private final ConfigService configService;

  @Override
  public String id() {
    return ID;
  }

  @Override
  public boolean isItemKey(@Nullable String name) {
    return name != null && ITEM_KEY.matcher(name).matches();
  }

  @Override
  public String candidateQuery() {
    TrackerConfig intake = configService.load().tracker();
    List<String> projects = intake.projectsOrAll();
    return "the Jira issues matching the JQL: assignee = \""
        + intake.assignee()
        + "\" AND status = \""
        + intake.startStatus()
        + "\""
        + (projects.isEmpty()
            ? ""
            : " AND project in ("
                + projects.stream().map(p -> "\"" + p + "\"").collect(Collectors.joining(", "))
                + ")");
  }

  @Override
  public boolean startsWork(TicketFacts facts) {
    TrackerConfig intake = configService.load().tracker();
    List<String> projects = intake.projectsOrAll();
    return same(facts.trackerStatus(), intake.startStatus())
        && same(facts.assignee(), intake.assignee())
        && (projects.isEmpty() || projects.stream().anyMatch(p -> same(facts.trackerProject(), p)));
  }

  @Override
  public boolean closesWork(TicketFacts facts) {
    return same(facts.trackerStatus(), configService.load().tracker().doneStatus());
  }

  @Override
  public String writeRequest(String ticketKey, TrackerWrite write) {
    return "Change the Jira issue "
        + ticketKey
        + "."
        + (write.transition().isEmpty()
            ? ""
            : " Move it to the status \""
                + write.transition()
                + "\": read the transitions Jira offers for the issue, then apply the one whose"
                + " target status is that status. If none leads there, change nothing and"
                + " answer failure.")
        + (write.comment().isEmpty()
            ? ""
            : " Add this comment to the issue, verbatim, as a new comment: "
                + Outside.fence("comment", write.comment()));
  }

  private static boolean same(@Nullable String read, @Nullable String configured) {
    return StageMatch.same(read, configured);
  }
}
