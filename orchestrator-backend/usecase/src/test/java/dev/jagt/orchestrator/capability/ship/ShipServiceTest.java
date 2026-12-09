package dev.jagt.orchestrator.capability.ship;

import static dev.jagt.orchestrator.service.TestCaseDoorBuilder.caseDoor;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.review.AuthorKind;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.service.CaseDoor;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.ThreadAuthors;
import dev.jagt.orchestrator.service.master.ReplyRight;
import dev.jagt.orchestrator.service.review.UnknownAuthors;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

class ShipServiceTest {

  @TempDir private Path root;
  private StateService stateService;
  private final ConfigService configService = mock(ConfigService.class);
  private final StepRelay relay = mock(StepRelay.class);
  private final WorktreeChanges changes = mock(WorktreeChanges.class);
  private final RequestNotes notes = mock(RequestNotes.class);
  private ShipService ships;

  @BeforeEach
  void oneProjectAndTasksAddressedByTheirId() {
    stateService = stateService().withRoot(root).build();
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of("demo", new ProjectConfig("/repo", "origin/main", "dev", List.of()))));
    when(configService.project("demo"))
        .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
    when(configService.project("web"))
        .thenReturn(new ProjectConfig("/web", "origin/master", "dev", List.of()));
    when(changes.holdsWork(anyString(), anyString(), anyString())).thenReturn(true);
    when(relay.write(anyString(), any(Step.class), anyString(), any(SessionStanding.class)))
        .thenReturn(true);
    CaseDoor door =
        caseDoor()
            .withRoot(root)
            .build(
                stateService,
                taskStops().withRoot(root).doors(stateService, new FakeClock()),
                new FakeClock());
    ships =
        new ShipService(
            stateService,
            configService,
            relay,
            changes,
            new ReplyRight(
                door, stateService, new UnknownAuthors(new ThreadAuthors(stateService, notes))));
  }

  @Test
  void handsTheShipToTheAgentAndWaitsForTheRequestItOpens() {
    stateService.putTask(
        "ABC-42",
        TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
            .ticket(tb -> tb.title("Widget layout is off"))
            .build());

    Outcome outcome = ships.ship("ABC-42");

    verify(relay)
        .write(
            eq("ABC-42"),
            eq(Step.SHIP),
            contains("Push branch ABC-42."),
            any(SessionStanding.class));
    assertThat(outcome.kind()).isEqualTo(Outcome.Kind.RELAYED);
    assertThat(outcome.message()).contains("relayed to the agent", "SHIPPING");
    assertThat(outcome.stamp()).isEqualTo("shipping");
  }

  @Test
  void asksTheAgentForOneShortSentenceWhenNoTicketNamesTheTask() {
    stateService.putTask(
        "worker-smoke-test",
        TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
            .ticket(tb ->
                tb.title(
                    "Worker smoke test, no ticket and no behaviour change: README.md lacks a new…"))
            .build());

    ships.ship("worker-smoke-test");

    ArgumentCaptor<String> instruction = ArgumentCaptor.captor();
    verify(relay)
        .write(
            eq("worker-smoke-test"),
            eq(Step.SHIP),
            instruction.capture(),
            any(SessionStanding.class));
    assertThat(instruction.getValue())
        .contains("ONE short imperative sentence you write")
        .doesNotContain("EXACTLY", "…", "STARTS with");
  }

  @Test
  void keepsTicketKeyAndSummaryAsTheTitleWhenTicketNamesTheTask() {
    stateService.putTask(
        "ABC-42",
        TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
            .ticket(
                tb -> tb.title("Widget layout is off").ticketUrl("https://tracker.example/ABC-42"))
            .build());

    ships.ship("ABC-42");

    ArgumentCaptor<String> instruction = ArgumentCaptor.captor();
    verify(relay)
        .write(eq("ABC-42"), eq(Step.SHIP), instruction.capture(), any(SessionStanding.class));
    assertThat(instruction.getValue()).contains("EXACTLY \"ABC-42 Widget layout is off\"");
  }

  @Test
  void namesTheTasksOwnBaseBranchAsWhatTheRequestMergesIntoWhenItHasOne() {
    stateService.putTask(
        "ABC-7",
        TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
            .ticket(tb -> tb.title("t").baseBranch("feature/parent"))
            .build());

    ships.ship("ABC-7");

    ArgumentCaptor<String> instruction = ArgumentCaptor.captor();
    verify(relay)
        .write(eq("ABC-7"), eq(Step.SHIP), instruction.capture(), any(SessionStanding.class));
    assertThat(instruction.getValue()).contains("merges into feature/parent");
  }

  @Test
  void namesEveryRepositoryTheTaskSpansSoNoneIsLeftUnshipped() {
    stateService.putTask(
        "ABC-42",
        TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
            .repos(
                List.of(
                    TaskRepo.of("demo", "/wt").withRemoteUrl("git@host:demo/demo.git"),
                    TaskRepo.of("web", "/wt-web").withRemoteUrl("git@host:demo/web.git")))
            .ticket(tb -> tb.title("Widget layout is off"))
            .build());

    ships.ship("ABC-42");

    ArgumentCaptor<String> instruction = ArgumentCaptor.captor();
    verify(relay)
        .write(eq("ABC-42"), eq(Step.SHIP), instruction.capture(), any(SessionStanding.class));
    assertThat(instruction.getValue())
        .contains("demo: /wt, merges into main")
        .contains("web: /wt-web, merges into master")
        .contains("a repository left behind is a half-shipped task");
  }

  @Test
  void leavesOutTheRepositoryHoldingNothingSoNoEmptyRequestIsOpened() {
    stateService.putTask(
        "ABC-42",
        TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
            .repos(
                List.of(
                    TaskRepo.of("demo", "/wt").withRemoteUrl("git@host:demo/demo.git"),
                    TaskRepo.of("web", "/wt-web").withRemoteUrl("git@host:demo/web.git")))
            .ticket(tb -> tb.title("Widget layout is off"))
            .build());
    when(changes.holdsWork("web", "/wt-web", "master")).thenReturn(false);

    Outcome outcome = ships.ship("ABC-42");

    ArgumentCaptor<String> instruction = ArgumentCaptor.captor();
    verify(relay)
        .write(eq("ABC-42"), eq(Step.SHIP), instruction.capture(), any(SessionStanding.class));
    assertThat(instruction.getValue()).contains("demo: /wt").doesNotContain("web: /wt-web");
    assertThat(outcome.message()).contains("nothing to ship in web");
  }

  @Test
  void shipsNothingWhereNoCaseSendsTheShipAtTheTasksStatus() {
    when(relay.write(anyString(), any(Step.class), anyString(), any(SessionStanding.class)))
        .thenReturn(false);
    stateService.putTask(
        "ABC-42",
        TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
            .ticket(tb -> tb.title("t"))
            .build());

    Outcome outcome = ships.ship("ABC-42");

    assertThat(outcome.kind()).isEqualTo(Outcome.Kind.NOTHING);
    assertThat(outcome.message()).contains("no case sends ship at REVIEW_PENDING");
  }

  @Test
  void shipsNothingWhenNoRepositoryOfTheTaskHoldsWork() {
    stateService.putTask(
        "ABC-42",
        TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
            .ticket(tb -> tb.title("t"))
            .build());
    when(changes.holdsWork("demo", "/wt", "main")).thenReturn(false);

    Outcome outcome = ships.ship("ABC-42");

    assertThat(outcome.kind()).isEqualTo(Outcome.Kind.NOTHING);
    assertThat(outcome.message()).contains("nothing to ship");
    verify(relay, never())
        .write(anyString(), any(Step.class), anyString(), any(SessionStanding.class));
  }

  @Test
  void shipsRepositoryAlreadyInReviewEvenWhenItHoldsNothingNew() {
    stateService.putTask(
        "ABC-42",
        TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
            .repos(
                List.of(
                    new TaskRepo(
                        "demo",
                        "/wt",
                        "git@host:demo/demo.git",
                        "https://code.example/demo/-/merge_requests/1")))
            .ticket(tb -> tb.title("t"))
            .build());
    when(changes.holdsWork("demo", "/wt", "main")).thenReturn(false);

    Outcome outcome = ships.ship("ABC-42");

    assertThat(outcome.kind()).isEqualTo(Outcome.Kind.RELAYED);
    verify(relay)
        .write(
            eq("ABC-42"),
            eq(Step.SHIP),
            contains("its request is already open"),
            any(SessionStanding.class));
  }

  @Test
  void refusesSecondShipWhileTheFirstIsStillRunning() {
    stateService.putTask(
        "ABC-42",
        TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
            .ticket(tb -> tb.title("t"))
            .build());
    AtomicReference<Outcome> reentrant = new AtomicReference<>();
    doAnswer(
            _ -> {
              reentrant.set(ships.ship("ABC-42"));
              return null;
            })
        .when(relay)
        .write(eq("ABC-42"), eq(Step.SHIP), anyString(), any(SessionStanding.class));

    ships.ship("ABC-42");

    assertThat(reentrant.get().message()).contains("already running");
    verify(relay).write(eq("ABC-42"), eq(Step.SHIP), anyString(), any(SessionStanding.class));
  }

  @Test
  void tellsTheAgentToResolveOnlyTheThreadsItActuallyFixed() {
    var posting = ConfigFile.defaults();
    var notPosting =
        ConfigFile.defaults().withCodeReview(posting.codeReview().withPostReviewReplies(false));

    assertThat(ShipService.repliesStep(posting, true))
        .contains("Resolve threads exactly as your `<review_replies>` rules say");
    assertThat(ShipService.repliesStep(notPosting, true)).doesNotContain("Resolve threads");
  }

  @Test
  void namesTheExactTitleAndTheRepositoryWhoseRequestIsStillMissing() {
    String instruction =
        ShipService.shipFacts(
            "ABC-42 Widget layout is off",
            "ABC-42",
            List.of(new ShipService.Target("demo", "/wt", "dev", false, true, true)),
            false,
            "");

    assertThat(instruction)
        .contains("EXACTLY \"ABC-42 Widget layout is off\"")
        .contains("demo: /wt, merges into dev — NO request yet, open one");
  }

  @Test
  void asksForRoundMessageAndNoNewRequestWhereOneIsAlreadyOpen() {
    String instruction =
        ShipService.shipFacts(
            "ABC-42 Widget layout is off",
            "ABC-42",
            List.of(new ShipService.Target("demo", "/wt", "dev", true, true, true)),
            false,
            "");

    assertThat(instruction)
        .contains("demo: /wt, merges into dev — its request is already open")
        .contains("STARTS with \"ABC-42\"");
  }

  @Test
  void asksForNoRequestAndOnlyPushFromRepositoryWithNoCodeHost() {
    String instruction =
        ShipService.shipFacts(
            "ABC-42 Widget layout is off",
            "ABC-42",
            List.of(new ShipService.Target("demo", "/wt", "dev", false, false, true)),
            false,
            "");

    assertThat(instruction)
        .contains(
            "demo: /wt, merges into dev — it has no code host: push the branch and open NO request")
        .contains("REVIEW_PENDING and no request URL")
        .doesNotContain("EXACTLY", "CI_POLLING");
  }

  @Test
  void asksForTheLinkOfTheHostedRepositoryAloneWhereTheOtherHasNoCodeHost() {
    String instruction =
        ShipService.shipFacts(
            "ABC-42 Widget layout is off",
            "ABC-42",
            List.of(
                new ShipService.Target("demo", "/wt", "dev", false, true, true),
                new ShipService.Target("web", "/wt-web", "dev", false, false, true)),
            true,
            "");

    assertThat(instruction)
        .contains("reviewRequests={\"demo\": \"<its url>\"}")
        .contains("web: /wt-web, merges into dev — it has no code host");
  }

  @Test
  void tellsTheAgentWhichRepositoryOfTwoRepoTaskIsRoundBehind() {
    String instruction =
        ShipService.shipFacts(
            "ABC-42 Widget layout is off",
            "ABC-42",
            List.of(
                new ShipService.Target("demo", "/wt", "dev", true, true, true),
                new ShipService.Target("web", "/wt-web", "dev", false, true, true)),
            true,
            "");

    assertThat(instruction)
        .contains("demo: /wt, merges into dev — its request is already open")
        .contains("web: /wt-web, merges into dev — NO request yet, open one");
  }

  @Test
  void asksForOneLinkBackFromTaskWithSingleRepository() {
    String instruction =
        ShipService.shipFacts(
            "ABC-42 Widget layout is off",
            "ABC-42",
            List.of(new ShipService.Target("demo", "/wt", "dev", false, true, true)),
            false,
            "");

    assertThat(instruction)
        .contains("CI_POLLING and reviewRequestUrl=<the url>")
        .doesNotContain("half-shipped");
  }

  @Test
  void asksForOneLinkPerProjectFromTaskSpanningRepositories() {
    String instruction =
        ShipService.shipFacts(
            "ABC-42 Widget layout is off",
            "ABC-42",
            List.of(
                new ShipService.Target("demo", "/wt", "dev", false, true, true),
                new ShipService.Target("web", "/wt-web", "dev", false, true, true)),
            true,
            "");

    assertThat(instruction)
        .contains("reviewRequests={\"demo\": \"<its url>\", \"web\": \"<its url>\"}");
  }

  @Test
  void speaksOfOneRequestWhereOnlyOneRepositoryCarriesWork() {
    stateService.putTask(
        "ABC-42",
        TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
            .ticket(tb -> tb.title("t"))
            .build());

    Outcome outcome = ships.ship("ABC-42");

    assertThat(outcome.message())
        .contains("until it reports the request")
        .doesNotContain("requests");
  }

  @Test
  void speaksOfRequestsWhereSeveralRepositoriesCarryWork() {
    stateService.putTask(
        "ABC-42",
        TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
            .repos(
                List.of(
                    TaskRepo.of("demo", "/wt").withRemoteUrl("git@host:demo/demo.git"),
                    TaskRepo.of("web", "/wt-web").withRemoteUrl("git@host:demo/web.git")))
            .ticket(tb -> tb.title("t"))
            .build());

    Outcome outcome = ships.ship("ABC-42");

    assertThat(outcome.message()).contains("until it reports the requests");
  }

  @Test
  void saysTheRepliesAreTheHumansToPostWherePostingWasTurnedOff() {
    stateService.putTask(
        "ABC-42",
        TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
            .ticket(tb -> tb.title("t"))
            .build());
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of("demo", new ProjectConfig("/repo", "origin/main", "dev", List.of())))
                .withCodeReview(
                    ConfigFile.CodeReviewConfig.defaults().withPostReviewReplies(false)));

    Outcome outcome = ships.ship("ABC-42");

    assertThat(outcome.message())
        .contains("review_replies.md is yours to post (postReviewReplies=false)");
  }

  @Test
  void refusesTaskThatIsNotThereNamingIt() {
    assertThatThrownBy(() -> ships.ship("ABC-9"))
        .isInstanceOf(Refusal.class)
        .hasMessageContaining("No task ABC-9")
        .extracting("code")
        .isEqualTo(Refusal.Code.NO_SUCH_TASK);
  }

  @Test
  void asksForNoPushAndNoRequestFromRepositoryWithNoRemote() {
    String instruction =
        ShipService.shipFacts(
            "ABC-42 Widget layout is off",
            "ABC-42",
            List.of(new ShipService.Target("demo", "/wt", "dev", false, false, false)),
            false,
            "");

    assertThat(instruction)
        .contains("Push nothing: no repository of this task has a remote.")
        .contains("demo: /wt, merges into dev — it has no remote: push nothing and open NO request")
        .doesNotContain("Push branch");
  }

  @Test
  void asksForTheRequestMapWhereOnlyOneRepositoryOfTwoRepoTaskCarriesWork() {
    stateService.putTask(
        "ABC-42",
        TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
            .repos(
                List.of(
                    TaskRepo.of("demo", "/wt").withRemoteUrl("git@host:demo/demo.git"),
                    TaskRepo.of("web", "/wt-web").withRemoteUrl("git@host:demo/web.git")))
            .ticket(tb -> tb.title("t"))
            .build());
    when(changes.holdsWork("web", "/wt-web", "master")).thenReturn(false);

    ships.ship("ABC-42");

    ArgumentCaptor<String> instruction = ArgumentCaptor.captor();
    verify(relay)
        .write(eq("ABC-42"), eq(Step.SHIP), instruction.capture(), any(SessionStanding.class));
    assertThat(instruction.getValue())
        .contains("reviewRequests={\"demo\": \"<its url>\"}")
        .doesNotContain("reviewRequestUrl");
  }

  @Test
  void asksForTheBareRequestUrlWhereTheTaskHasOneRepository() {
    stateService.putTask(
        "ABC-42",
        TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
            .ticket(tb -> tb.title("t"))
            .build());

    ships.ship("ABC-42");

    ArgumentCaptor<String> instruction = ArgumentCaptor.captor();
    verify(relay)
        .write(eq("ABC-42"), eq(Step.SHIP), instruction.capture(), any(SessionStanding.class));
    assertThat(instruction.getValue())
        .contains("reviewRequestUrl=<the url>")
        .doesNotContain("reviewRequests=");
  }

  @Test
  void postsAnUnknownBlockAsTheKindTheHostNowNamesWhenTheShipRuns() throws Exception {
    Path replies = root.resolve("review_replies.md");
    Files.writeString(replies, "## http://mr/2#note_9\nAuthor: unknown coderabbitai\n\nDone.\n");
    stateService.putTask(
        "ABC-42",
        TaskStateBuilder.of("demo", root.toString(), TaskStatus.REVIEW_PENDING)
            .repos(
                List.of(
                    new TaskRepo("demo", root.toString(), null, "http://mr/1"),
                    new TaskRepo("web", "/wt-web", null, "http://mr/2")))
            .build());
    when(notes.notes(anyString(), eq("http://mr/1")))
        .thenReturn(new Answer<>(Optional.of(List.of()), TokenUsage.NONE));
    when(notes.notes(anyString(), eq("http://mr/2")))
        .thenReturn(
            new Answer<>(
                Optional.of(
                    List.of(
                        RequestNote.defaults()
                            .withAuthor("coderabbitai")
                            .withKind(AuthorKind.BOT))),
                TokenUsage.NONE));

    ships.ship("ABC-42");

    assertThat(replies).content().contains("Author: bot coderabbitai").doesNotContain("unknown");
  }

  @Test
  void leavesAnUnknownBlockUnknownWhenTheHostCannotBeRead() throws Exception {
    Path replies = root.resolve("review_replies.md");
    String drafted = "## http://mr/2#note_9\nAuthor: unknown coderabbitai\n\nDone.\n";
    Files.writeString(replies, drafted);
    stateService.putTask(
        "ABC-42",
        TaskStateBuilder.of("demo", root.toString(), TaskStatus.REVIEW_PENDING)
            .repos(
                List.of(
                    new TaskRepo("demo", root.toString(), null, "http://mr/1"),
                    new TaskRepo("web", "/wt-web", null, "http://mr/2")))
            .build());
    when(notes.notes(anyString(), anyString()))
        .thenReturn(Answer.failed(TokenUsage.NONE, "rate limit exceeded"));

    ships.ship("ABC-42");

    assertThat(replies).content().isEqualTo(drafted);
  }

  @Nested
  class MasterShip {

    @BeforeEach
    void reviewPendingTaskUnderActingMaster() {
      stateService.putTask(
          "ABC-42",
          TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
              .ticket(tb -> tb.title("t"))
              .build());
      when(configService.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withArbiter(ConfigFile.ArbiterConfig.defaults().withMode("act"))
                  .withProjects(
                      Map.of("demo", new ProjectConfig("/repo", "origin/main", "dev", List.of()))));
    }

    @Test
    void forbidsTheRepliesOfMasterShipWhereNoMasterCaseAllowsTheReply() {
      OriginContext.as(ActionOrigin.MASTER, () -> ships.ship("ABC-42"));

      verify(relay)
          .write(
              eq("ABC-42"),
              eq(Step.SHIP),
              contains("this ship is the Master session's"),
              any(SessionStanding.class));
    }

    @Test
    void leavesTheRepliesOfMasterShipToTheSessionWhereMasterCaseAllowsThem() throws Exception {
      Files.createDirectories(root.resolve("roles/master"));
      Files.writeString(
          root.resolve("roles/master/cases.md"),
          """
          ## reply

          move: reply
          at: REVIEW_PENDING
          by: master
          The Master lets the session reply.
          """);

      OriginContext.as(ActionOrigin.MASTER, () -> ships.ship("ABC-42"));

      verify(relay)
          .write(
              eq("ABC-42"),
              eq(Step.SHIP),
              contains("post each drafted reply"),
              any(SessionStanding.class));
    }
  }
}
