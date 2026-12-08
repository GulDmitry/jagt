package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.ChartRegions.regionEdge;
import static dev.jagt.orchestrator.flow.ChartRegions.takes;
import static dev.jagt.orchestrator.flow.RegionIds.REQUEST;

import dev.jagt.orchestrator.flow.repo.RequestPhase;
import dev.jagt.statechart.StatechartBuilder;

/** The region of a task's review requests. */
final class RequestRegions {

  private RequestRegions() {}

  static void requests(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {
    chart.states().region(REQUEST, RequestPhase.NONE);
    for (RequestPhase from : RequestPhase.values()) {
      regionEdge(
          chart,
          REQUEST,
          from,
          "linked, open",
          takes(
              TaskMove.RequestLinked.class,
              move -> move instanceof TaskMove.RequestLinked linked && linked.opens()),
          RequestRegions::linksRequests,
          RequestPhase.OPEN);
      regionEdge(
          chart,
          REQUEST,
          from,
          "linked, standing",
          takes(
              TaskMove.RequestLinked.class,
              move -> move instanceof TaskMove.RequestLinked linked && !linked.opens()),
          RequestRegions::linksRequests,
          from);
    }
    chart
        .transitions()
        .onMatching(
            REQUEST,
            RequestPhase.NONE,
            TaskMove.RepoAttached.class,
            "repository added with a request",
            RequestRegions::attachesRequest)
        .to(RequestPhase.OPEN);
    chart
        .transitions()
        .onMatching(
            REQUEST,
            RequestPhase.MERGED,
            TaskMove.RepoAttached.class,
            "repository added with a request merged",
            RequestRegions::attachesMergedRequest)
        .internal();
    chart
        .transitions()
        .onMatching(
            REQUEST,
            RequestPhase.MERGED,
            TaskMove.RepoAttached.class,
            "repository added without one",
            TaskMove.RepoAttached.class::isInstance)
        .to(RequestPhase.OPEN);
    for (RequestPhase from : RequestPhase.values()) {
      for (RequestPhase to : RequestPhase.values()) {
        regionEdge(
            chart,
            REQUEST,
            from,
            "repository left",
            takes(
                TaskMove.RepoLeft.class,
                move -> move instanceof TaskMove.RepoLeft left && left.after() == to),
            RequestRegions::leavesRepo,
            to);
      }
    }
    regionEdge(
        chart,
        REQUEST,
        RequestPhase.OPEN,
        "merged (all)",
        takes(ChartRegions.MERGE_READS, RequestRegions::completesMerge),
        RequestRegions::mergesRequest,
        RequestPhase.MERGED);
    regionEdge(
        chart,
        REQUEST,
        RequestPhase.OPEN,
        "merge read (some)",
        takes(ChartRegions.MERGE_READS, RequestRegions::readsMerge),
        RequestRegions::mergesRequest,
        RequestPhase.OPEN);
    regionEdge(
        chart,
        REQUEST,
        RequestPhase.MERGED,
        "merged (all)",
        takes(ChartRegions.MERGE_READS, RequestRegions::completesMerge),
        RequestRegions::mergesRequest,
        RequestPhase.MERGED);
    regionEdge(
        chart,
        REQUEST,
        RequestPhase.MERGED,
        "unmerged (some)",
        takes(ChartRegions.MERGE_READS, RequestRegions::readsMerge),
        RequestRegions::mergesRequest,
        RequestPhase.OPEN);
    regionEdge(
        chart,
        REQUEST,
        RequestPhase.NONE,
        "merge recorded unrequested",
        takes(ChartRegions.MERGE_READS, RequestRegions::readsMerge),
        RequestRegions::mergesRequest,
        RequestPhase.NONE);
  }

  private static boolean attachesRequest(TaskMove move) {
    return move instanceof TaskMove.RepoAttached attached && attached.repo().hasReviewRequest();
  }

  private static boolean attachesMergedRequest(TaskMove move) {
    return attachesRequest(move) && ((TaskMove.RepoAttached) move).repo().wasMerged();
  }

  private static boolean readsMerge(TaskMove move) {
    return move instanceof TaskMove.MergedByHost || move instanceof TaskMove.MergedByGit;
  }

  private static boolean completesMerge(TaskMove move) {
    return (move instanceof TaskMove.MergedByHost host && host.completes())
        || (move instanceof TaskMove.MergedByGit git && git.completes());
  }

  private static TaskEffect linksRequests(TaskMove move) {
    TaskMove.RequestLinked linked = (TaskMove.RequestLinked) move;
    return new TaskEffect.LinksRequests(linked.byProject(), linked.url(), linked.newRound());
  }

  private static TaskEffect mergesRequest(TaskMove move) {
    return move instanceof TaskMove.MergedByGit git
        ? new TaskEffect.MergesRequest(git.project(), git.merged())
        : new TaskEffect.MergesRequestByHost(((TaskMove.MergedByHost) move).project());
  }

  private static TaskEffect leavesRepo(TaskMove move) {
    return new TaskEffect.LeavesRepo(((TaskMove.RepoLeft) move).project());
  }
}
