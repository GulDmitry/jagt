package dev.jagt.orchestrator.task;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.Standing;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class TaskStateFileCompatibilityTest {

  @Test
  void pointsToldOnceSurviveWriteAndRead() {
    TaskState task =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .round(rb -> rb.told(ToldOnce.none().withPoint("deployed", "abc")))
            .build();
    JsonMapper mapper = new JsonMapper();

    TaskState read = mapper.readValue(mapper.writeValueAsString(task), TaskState.class);

    assertThat(read.round().toldOrNone().saidPoint("deployed", "abc")).isTrue();
  }

  @Test
  void stopsOwedSurviveWriteAndReadOldestFirst() {
    TaskStop miss = new TaskStop(TaskStop.Trigger.MISS, 1, "no case");
    TaskStop failed = new TaskStop(TaskStop.Trigger.ACCEPTANCE_FAILED, 2, "row 3");
    TaskState task =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.pending(new Standing.Pending(null, List.of(miss, failed))))
            .build();
    JsonMapper mapper = new JsonMapper();

    TaskState read = mapper.readValue(mapper.writeValueAsString(task), TaskState.class);

    assertThat(read.standing().owedStops()).containsExactly(miss, failed);
  }

  @Test
  void aPendingWithoutOwedStopsReadsAsNoneOwed() {
    JsonMapper mapper = new JsonMapper();

    Standing.Pending read = mapper.readValue("{}", Standing.Pending.class);

    assertThat(read.owedStops()).isEmpty();
  }

  @Test
  void currentStateFileIsWrittenBackKeyForKey() {
    String json =
        """
        {
        "repos":[{"project":"proj","worktreePath":"/wt","remoteUrl":"https://remote.example/p.git","mrUrl":"https://host.example/mr/1","merged":true,"hostMerged":false}],
        "status":"DEPLOYED",
        "lastActiveTimestamp":11,
        "message":"line",
        "report":"QUESTION",
        "alias":"abc",
        "title":"A title",
        "ticketUrl":"https://tracker.example/ABC-42",
        "baseBranch":"develop",
        "mrCreatedAt":12,
        "requestOpenedAt":13,
        "lastPolledAt":14,
        "autoReview":true,
        "pipelineStatus":"failed",
        "checksUnread":[{"at":15,"cause":"timeout"}],
        "approved":true,
        "usage":{"calls":1,"inputTokens":2,"cachedInputTokens":3,"outputTokens":4,"costUsd":5.5,"coldStarts":6,"warmStarts":7,"unpricedCalls":8},
        "agentSpend":{"usage":{"calls":1,"inputTokens":2,"cachedInputTokens":3,"outputTokens":4,"costUsd":5.5,"coldStarts":0,"warmStarts":0},"marks":{"log":9}},
        "history":[{"status":"NEW","at":1,"origin":"BOARD","why":"why","tree":"tree"}],
        "refusals":{"SESSION_LINE":2},
        "gitTrust":{"recorded":{"hooks":"h1"},"changed":"hooks"},
        "probes":[{"kind":"COMMAND","repo":"proj","words":["make"],"exit":1,"passed":false,"excerpt":"out"}],
        "planGate":"REQUIRED",
        "trail":{"rounds":[{"at":16,"threads":2,"digest":"dg","key":"thread t1 n2\\nhead h3"}],"since":17,"unread":["CAPPED"]},
        "stop":{"trigger":"STALLED","at":18,"evidence":"ev","request":"rq"},
        "repoRequest":"other",
        "turn":{"step":"ship","id":3,"digest":"dg","since":19,"marks":{"k":"v"},"run":[20]},
        "switches":{"sw":"yes - why"},
        "infraRetries":[{"at":21,"project":"proj","pipelineUrl":"https://host.example/p/1","jobs":"j","reason":"r","sent":true,"attempt":1,"of":3}],
        "checksTip":"tip1",
        "headTip":"tip2",
        "deployment":{"pressedAt":22,"targets":[{"project":"proj","deployBranch":"","fixes":[],"pushedAt":0}],"at":0},
        "session":{"movedAt":23,"workStartedAt":0,"reportedAt":0,"halt":{"kind":"FAILED","at":24,"cause":"c"},"quietSince":0,"log":"log","askedAt":29,"generation":2,"window":{"state":"RUNNING","at":25,"printedAt":26}},
        "told":{"unreadable":"28","windowElapsed":"27"},
        "waits":[{"since":29,"until":30,"why":"QUESTION"}],
        "roles":{"acceptance":{"reading":"r","passed":"p","roundDigest":"d","roundRows":"rows"}},
        "master":{"left":"l","unanswered":"u","pressedDeploy":"p","seal":"s","sealedRound":31,"askedStop":"a","liftedStops":2}
        }
        """;
    JsonMapper mapper = new JsonMapper();

    TaskState task = mapper.readValue(json, TaskState.class);

    assertThat(mapper.readTree(mapper.writeValueAsString(task))).isEqualTo(mapper.readTree(json));
  }

  @Test
  void stateFileInAnOlderShapeIsWrittenBackAsTheCurrentOne() {
    String old =
        """
        {
        "repos":[{"project":"proj","worktreePath":"/wt","remoteUrl":"https://remote.example/p.git","mrUrl":"https://host.example/mr/1"}],
        "status":"DEPLOYED",
        "lastActiveTimestamp":11,
        "message":"line",
        "report":"QUESTION",
        "alias":"abc",
        "title":"A title",
        "ticketUrl":"https://tracker.example/ABC-42",
        "baseBranch":"develop",
        "mrCreatedAt":12,
        "requestOpenedAt":13,
        "lastPolledAt":14,
        "silentSince":32,
        "autoReview":true,
        "pipelineStatus":"failed",
        "pipelineUnread":true,
        "approved":true,
        "usage":{"calls":1,"inputTokens":2,"cachedInputTokens":3,"outputTokens":4,"costUsd":5.5,"coldStarts":6,"warmStarts":7,"unpricedCalls":8},
        "agentSpend":{"usage":{"calls":1,"inputTokens":2,"cachedInputTokens":3,"outputTokens":4,"costUsd":5.5,"coldStarts":0,"warmStarts":0},"marks":{"log":9}},
        "history":[{"status":"NEW","at":1,"origin":"BOARD","why":"why","tree":"tree"}],
        "refusals":{"SESSION_LINE":2},
        "gitTrust":{"recorded":{"hooks":"h1"},"changed":"hooks"},
        "probes":[{"kind":"COMMAND","repo":"proj","words":["make"],"exit":1,"passed":false,"excerpt":"out"}],
        "planGate":"REQUIRED",
        "loop":{"rounds":[{"at":16,"threads":2,"failing":"job","digest":"dg","notes":"nt"}],"since":17,"stop":{"trigger":"STALLED","at":18,"evidence":"ev","request":"rq"}},
        "repoRequest":"other",
        "turn":{"step":"ship","id":3,"digest":"dg","since":19,"marks":{"k":"v"},"run":[20]},
        "switches":{"sw":"yes - why"},
        "infraRetries":[{"at":21,"project":"proj","pipelineUrl":"https://host.example/p/1","jobs":"j","reason":"r","sent":true,"attempt":1,"of":3}],
        "checksTip":"tip1",
        "headTip":"tip2",
        "session":{"movedAt":23,"workStartedAt":0,"reportedAt":0,"quietSince":0,"log":"log","stampedAsk":true,"generation":2,"halt":{"kind":"FAILED","at":24,"cause":"c"},"window":{"state":"RUNNING","at":25,"printedAt":26}},
        "told":{"windowElapsed":27,"unreadable":28},
        "waits":[{"since":29,"until":30,"why":"QUESTION"}],
        "roles":{"acceptance":{"reading":"r","passed":"p","roundDigest":"d","roundRows":"rows"}},
        "master":{"left":"l","unanswered":"u","pressedDeploy":"p","seal":"s","sealedRound":31,"askedStop":"a","liftedStops":2}
        }
        """;
    String current =
        """
        {
        "repos":[{"project":"proj","worktreePath":"/wt","remoteUrl":"https://remote.example/p.git","mrUrl":"https://host.example/mr/1"}],
        "status":"DEPLOYED",
        "lastActiveTimestamp":11,
        "message":"line",
        "report":"QUESTION",
        "alias":"abc",
        "title":"A title",
        "ticketUrl":"https://tracker.example/ABC-42",
        "baseBranch":"develop",
        "mrCreatedAt":12,
        "requestOpenedAt":13,
        "lastPolledAt":14,
        "autoReview":true,
        "pipelineStatus":"failed",
        "checksUnread":[{"at":0,"cause":""}],
        "approved":true,
        "usage":{"calls":1,"inputTokens":2,"cachedInputTokens":3,"outputTokens":4,"costUsd":5.5,"coldStarts":6,"warmStarts":7,"unpricedCalls":8},
        "agentSpend":{"usage":{"calls":1,"inputTokens":2,"cachedInputTokens":3,"outputTokens":4,"costUsd":5.5,"coldStarts":0,"warmStarts":0},"marks":{"log":9}},
        "history":[{"status":"NEW","at":1,"origin":"BOARD","why":"why","tree":"tree"}],
        "refusals":{"SESSION_LINE":2},
        "gitTrust":{"recorded":{"hooks":"h1"},"changed":"hooks"},
        "probes":[{"kind":"COMMAND","repo":"proj","words":["make"],"exit":1,"passed":false,"excerpt":"out"}],
        "planGate":"REQUIRED",
        "trail":{"rounds":[{"at":16,"threads":2,"digest":"dg","key":""}],"since":17},
        "stop":{"trigger":"STALLED","at":18,"evidence":"ev","request":"rq"},
        "repoRequest":"other",
        "turn":{"step":"ship","id":3,"digest":"dg","since":19,"marks":{"k":"v"},"run":[20]},
        "switches":{"sw":"yes - why"},
        "infraRetries":[{"at":21,"project":"proj","pipelineUrl":"https://host.example/p/1","jobs":"j","reason":"r","sent":true,"attempt":1,"of":3}],
        "checksTip":"tip1",
        "headTip":"tip2",
        "session":{"movedAt":23,"workStartedAt":0,"reportedAt":0,"halt":{"kind":"FAILED","at":24,"cause":"c"},"quietSince":0,"log":"log","askedAt":1,"generation":2,"window":{"state":"RUNNING","at":25,"printedAt":26}},
        "told":{"unreadable":"28","windowElapsed":"27"},
        "waits":[{"since":29,"until":30,"why":"QUESTION"}],
        "roles":{"acceptance":{"reading":"r","passed":"p","roundDigest":"d","roundRows":"rows"}},
        "master":{"left":"l","unanswered":"u","pressedDeploy":"p","seal":"s","sealedRound":31,"askedStop":"a","liftedStops":2}
        }
        """;
    JsonMapper mapper = new JsonMapper();

    TaskState task = mapper.readValue(old, TaskState.class);

    assertThat(mapper.readTree(mapper.writeValueAsString(task)))
        .isEqualTo(mapper.readTree(current));
  }

  @Test
  void sessionAskFlaggedInAnOldFileStillStandsAsAsked() {
    String old =
        """
        {"status":"IN_PROGRESS","lastActiveTimestamp":5,"mrCreatedAt":0,"lastPolledAt":0,
         "repos":[{"project":"proj","worktreePath":"/wt"}],
         "session":{"movedAt":5,"workStartedAt":0,"reportedAt":0,"quietSince":0,"stampedAsk":true,"generation":1}}
        """;

    TaskState task = new JsonMapper().readValue(old, TaskState.class);

    assertThat(task.work().session().hasStampedAsk()).isTrue();
  }

  @Test
  void stateFileWrittenWhileTheRoleWasCalledQaLoadsItsStopAndOriginUnderTheNewNames() {
    String json =
        """
        {"status":"IN_PROGRESS","lastActiveTimestamp":5,"mrCreatedAt":0,"lastPolledAt":0,
         "repos":[{"project":"proj","worktreePath":"/wt"}],
         "history":[{"status":"IN_PROGRESS","at":1,"origin":"QA"}],
         "stop":{"trigger":"QA_FAILED","at":2,"evidence":"ev"},
         "turn":{"step":"acceptance-round","id":3,"digest":"","since":4}}
        """;
    JsonMapper mapper = new JsonMapper();

    TaskState task = mapper.readValue(json, TaskState.class);

    assertThat(task.standing().history().getFirst().origin()).isEqualTo(ActionOrigin.ACCEPTANCE);
    assertThat(Objects.requireNonNull(task.work().stop()).trigger())
        .isEqualTo(TaskStop.Trigger.ACCEPTANCE_FAILED);
    assertThat(mapper.writeValueAsString(task))
        .contains("\"ACCEPTANCE\"", "\"ACCEPTANCE_FAILED\"")
        .doesNotContain("\"QA\"", "QA_FAILED");
  }

  @Test
  void historyEntryWithoutCheckerRoleLoadsAndWritesNoRoleKey() {
    String json =
        """
        {"status":"IN_PROGRESS","lastActiveTimestamp":5,"mrCreatedAt":0,"lastPolledAt":0,
         "repos":[{"project":"proj","worktreePath":"/wt"}],
         "history":[{"status":"IN_PROGRESS","at":1,"origin":"ACCEPTANCE"}]}
        """;
    JsonMapper mapper = new JsonMapper();

    TaskState task = mapper.readValue(json, TaskState.class);

    assertThat(task.standing().history().getFirst().role()).isNull();
    assertThat(mapper.writeValueAsString(task)).doesNotContain("\"role\"");
  }

  @Test
  void stateFileWrittenBeforeLaterPlansLoadsWithNoPlanApprovedYet() {
    String json =
        """
        {"status":"PLAN_PENDING","lastActiveTimestamp":5,"mrCreatedAt":0,"lastPolledAt":0,
         "repos":[{"project":"proj","worktreePath":"/wt"}]}
        """;

    TaskState task = new JsonMapper().readValue(json, TaskState.class);

    assertThat(task.gate().planApproved()).isFalse();
  }

  @Test
  void planApprovedSurvivesWriteAndRead() {
    TaskState task =
        TaskStateBuilder.of("api", "/wt", TaskStatus.PLAN_PENDING)
            .gate(gb -> gb.planApproved(true))
            .build();
    JsonMapper mapper = new JsonMapper();

    TaskState read = mapper.readValue(mapper.writeValueAsString(task), TaskState.class);

    assertThat(read.gate().planApproved()).isTrue();
  }
}
