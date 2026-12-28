package dev.jagt.orchestrator.flow.capability;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.ticket.Keeps;
import dev.jagt.orchestrator.task.ticket.TrackerEvent;
import dev.jagt.orchestrator.task.ticket.TrackerPost;
import dev.jagt.orchestrator.task.ticket.TrackerWrite;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TaskActionTest {

  @Nested
  class RetiredVerbLookup {
    @Test
    void resolvesRetiredSpellingTypedInAnyCase() {
      assertThat(TaskAction.byRetiredVerb("REVIEW")).contains(TaskAction.SWEEP);
    }

    @Test
    void answersNothingForWireIdThatIsNoLongerVerb() {
      assertThat(TaskAction.byId("review")).isEmpty();
    }

    @Test
    void answersNothingForRetiredLookupOfCurrentVerb() {
      assertThat(TaskAction.byRetiredVerb("sweep")).isEmpty();
    }

    @Test
    void explainsRetiredVerbWithoutSuccessorTypedInAnyCase() {
      assertThat(TaskAction.whyRetired(" PRUNE "))
          .hasValueSatisfying(why -> assertThat(why).contains("jagt has no `prune`"));
    }

    @Test
    void explainsNothingForVerbThatWasNeverRetired() {
      assertThat(TaskAction.whyRetired("ship")).isEmpty();
    }

    @Test
    void listsWhatVerbWasRenamedFromAndNothingForOneThatWasNot() {
      assertThat(TaskAction.SWEEP.retiredVerbs()).containsExactly("review");
      assertThat(TaskAction.SHIP.retiredVerbs()).isEmpty();
    }
  }

  @Nested
  class TabVerbs {
    @ParameterizedTest
    @CsvSource({"CODE,tab,''", "DIFF,tab,''", "FOCUS,tool,f", "SHIP,flow,s"})
    void givesCodeAndDiffNoKeyAndTheTabGroupSoNoCardDrawsThem(
        TaskAction action, String group, String key) {
      assertThat(action.group().id()).isEqualTo(group);
      assertThat(action.key()).isEqualTo(key);
    }
  }

  @Nested
  class VerbTyping {
    @ParameterizedTest
    @CsvSource({
      "ADD_REPO,true,false",
      "REMOVE_REPO,true,true",
      "SHIP,false,false",
      "DONE,false,false"
    })
    void letsHumanTypeProjectForTheRepositoryVerbsAndGivesRemovalNoButton(
        TaskAction action, boolean takesProject, boolean typed) {
      assertThat(action.takesProject()).isEqualTo(takesProject);
      assertThat(action.typed()).isEqualTo(typed);
    }

    @ParameterizedTest
    @CsvSource({"RUN,true", "ADD_REPO,false", "SHIP,false"})
    void letsHumanTypeLineOnlyForRun(TaskAction action, boolean takesLine) {
      assertThat(action.takesLine()).isEqualTo(takesLine);
    }

    @Test
    void writesWhatHumanTypesAsTheVerbAndItsArgument() {
      assertThat(TaskAction.SHIP.usage()).isEqualTo("ship <ticket>");
      assertThat(TaskAction.CODE.usage()).isEqualTo("code <ticket> [diff]");
    }

    @Test
    void resolvesWireIdToItsVerbAndNothingElse() {
      assertThat(TaskAction.byId("deploy")).contains(TaskAction.DEPLOY);
      assertThat(TaskAction.byId("Deploy")).isEmpty();
    }
  }

  @Nested
  class VerbDisplayAndKeys {
    @Test
    void noVerbTakesKeyTheBoardKeepsForItself() {
      List<String> keys = Arrays.stream(TaskAction.values()).map(TaskAction::key).toList();

      assertThat(keys).doesNotContainAnyElementsOf(List.of("t", "j", "k", "n", "/"));
    }

    @ParameterizedTest
    @CsvSource({
      "FOCUS,true",
      "CODE,true",
      "DIFF,true",
      "SHIP,false",
      "DEPLOY,false",
      "RESPAWN,false"
    })
    void callsOnlyTheVerbsThatLookAtTaskReadOnly(TaskAction action, boolean readOnly) {
      assertThat(action.readOnly()).isEqualTo(readOnly);
    }

    @Test
    void sortsTheMostUsedVerbsLowest() {
      assertThat(TaskAction.SWEEP.rank()).isLessThan(TaskAction.SHIP.rank());
      assertThat(TaskAction.SHIP.rank()).isLessThan(TaskAction.DEPLOY.rank());
      assertThat(TaskAction.DEPLOY.rank()).isLessThan(TaskAction.DONE.rank());
    }

    @Test
    void describesVerbInTheWordsEverySurfaceRenders() {
      assertThat(TaskAction.DEPLOY.hint())
          .isEqualTo("merge the task branch into the deploy branch and push");
    }

    @Test
    void asksOnlyBeforePressThatCannotBeTakenBack() {
      assertThat(TaskAction.DEPLOY.confirmation("ABC-1", List.of("php → main")))
          .contains("Deploy ABC-1?\n\nThis merges and pushes:\nphp → main");
      assertThat(TaskAction.SHIP.confirmation("ABC-1", List.of("php → main"))).isEmpty();
    }
  }

  @Nested
  class PostVerbHint {
    @Test
    @Tag("scenario:tracker-events/a-draft-is-read-on-its-verb")
    void namesWhatEachWaitingDraftWouldWrite() {
      TaskState drafted =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .ticket(ticket ->
                  ticket.trackerPosts(
                      List.of(
                          new TrackerPost(
                              TrackerEvent.REQUEST_OPENED,
                              TrackerPost.State.DRAFT,
                              new TrackerWrite("In Review", "request https://host/r/7")),
                          new TrackerPost(
                              TrackerEvent.TAKEN,
                              TrackerPost.State.POSTED,
                              new TrackerWrite("In Progress", "")))))
              .build();

      assertThat(TaskAction.APPROVE_POST.hint(drafted))
          .endsWith(": requestOpened moves to In Review comments request https://host/r/7");
    }
  }

  @Nested
  class ShelveVerb {
    @Test
    @Tag("scenario:board-workspace/a-task-is-shelved-and-taken-back")
    void turnsItsLabelToTheTakeBackOnceTheTaskIsShelved() {
      TaskState working = TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build();
      TaskState shelved =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .ticket(ticket -> ticket.keeps(Keeps.none().withShelved(true)))
              .build();

      assertThat(TaskAction.SHELVE.label(working)).isEqualTo("Shelve");
      assertThat(TaskAction.SHELVE.label(shelved)).isEqualTo("Unshelve");
    }

    @Test
    @Tag("scenario:board-workspace/a-task-is-shelved-and-taken-back")
    void turnsItsHintToTheTakeBackOnlyForTheShelveVerbOnShelvedTask() {
      TaskState working = TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build();
      TaskState shelved =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .ticket(ticket -> ticket.keeps(Keeps.none().withShelved(true)))
              .build();

      assertThat(TaskAction.SHELVE.hint(shelved))
          .isEqualTo("take the task back from the shelf into its own group");
      assertThat(TaskAction.SHELVE.hint(working)).isEqualTo(TaskAction.SHELVE.hint());
      assertThat(TaskAction.DEPLOY.hint(shelved)).isEqualTo(TaskAction.DEPLOY.hint());
      assertThat(TaskAction.SHELVE.hint(working)).isNotEmpty();
    }
  }
}
