package dev.jagt.orchestrator.stand;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

public class StandStore {

  public static final String ACTOR = "stand-actor";
  public static final String OPEN = "open";

  private final JsonFolder tickets;
  private final MergeRequests requests;
  private final ReviewThreads threads;
  private final PullRequests pulls;
  private final ReviewNotes notes;
  private final Path approvals;
  private final String baseUrl;

  public StandStore(Path directory, String baseUrl) {
    Path ticketsDirectory = directory.resolve("tickets");
    Path requestsDirectory = directory.resolve("requests");
    Path pullsDirectory = directory.resolve("pulls");
    Path notesDirectory = directory.resolve("notes");
    this.approvals = directory.resolve("approvals.log");
    this.baseUrl = baseUrl;
    try {
      Files.createDirectories(ticketsDirectory);
      Files.createDirectories(requestsDirectory);
      Files.createDirectories(pullsDirectory);
      Files.createDirectories(notesDirectory);
    } catch (IOException e) {
      throw new StandFailure("cannot create the stand directory " + directory, e);
    }
    tickets = new JsonFolder(ticketsDirectory);
    requests = new MergeRequests(new JsonFolder(requestsDirectory), baseUrl);
    threads = new ReviewThreads(requests);
    pulls = new PullRequests(new JsonFolder(pullsDirectory));
    notes = new ReviewNotes(new JsonFolder(notesDirectory), pulls);
  }

  public MergeRequests requests() {
    return requests;
  }

  public ReviewThreads threads() {
    return threads;
  }

  public PullRequests pulls() {
    return pulls;
  }

  public ReviewNotes notes() {
    return notes;
  }

  public synchronized ObjectNode seedTicket(
      String key, String title, String description, String status) {
    ObjectNode ticket = tickets.object();
    ticket
        .put("key", key)
        .put("title", title)
        .put("description", description)
        .put("status", status);
    ticket
        .put("url", baseUrl + "/tickets/" + key)
        .put("project", key.substring(0, key.indexOf('-')));
    ticket.put("assignee", "").putArray("labels");
    tickets.write(key + ".json", ticket);
    return ticket;
  }

  public synchronized ObjectNode ticket(String key) {
    String file = key + ".json";
    if (!tickets.exists(file)) {
      throw new StandFailure("no ticket " + key);
    }
    return tickets.read(file);
  }

  public synchronized ArrayNode allTickets() {
    return tickets.readAll();
  }

  public synchronized void recordApproval(String attempt) {
    try {
      Files.writeString(
          approvals,
          StandClock.now() + " " + attempt.replace('\n', ' ') + "\n",
          StandardOpenOption.CREATE,
          StandardOpenOption.APPEND);
    } catch (IOException e) {
      throw new StandFailure("cannot record the attempt " + attempt, e);
    }
  }
}
