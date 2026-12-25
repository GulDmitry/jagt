package dev.jagt.orchestrator.task.observe;

import java.util.List;
import java.util.Optional;

/**
 * What the host's driver names of a request's round, no model involved; unread where a thread, a
 * page or a job could not be read.
 */
public sealed interface RoundIds extends Observation {

  static RoundIds unread(Observation.Cause cause) {
    return new Unread(cause);
  }

  /** The round of a git tree no host names: the tree's key is its one thread and note. */
  static RoundIds forTree(String treeKey) {
    HostId tree = new HostId(treeKey);
    return new Read(List.of(new OpenThread(tree, tree)), Optional.empty(), List.of());
  }

  /** The round of a request holding no open thread and no failing job, at its head commit. */
  static RoundIds atHead(HostId head) {
    return new Read(List.of(), Optional.of(head), List.of());
  }

  /**
   * Open threads awaiting an answer, each with its newest note; the head commit, none where the
   * host names none; the ids of the jobs failing there. Its coverage is every id it names, so a
   * round naming nothing is never whole.
   */
  record Read(List<OpenThread> threads, Optional<HostId> head, List<HostId> failingJobs)
      implements RoundIds {

    public Read {
      threads = List.copyOf(threads);
      failingJobs = List.copyOf(failingJobs);
    }

    @Override
    public Coverage coverage() {
      int named = threads.size() + failingJobs.size() + (head.isPresent() ? 1 : 0);
      return new Coverage(named, named);
    }

    public Read withFailingJobs(List<HostId> jobs) {
      return new Read(threads, head, jobs);
    }
  }

  record OpenThread(HostId thread, HostId newestNote) {}

  record Unread(Observation.Cause cause) implements RoundIds {

    @Override
    public Coverage coverage() {
      return Coverage.NONE;
    }
  }
}
