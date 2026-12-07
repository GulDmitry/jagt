package dev.jagt.statechart;

import static dev.jagt.statechart.TestIrpBuilder.NODE;
import static dev.jagt.statechart.TestIrpBuilder.PEER;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.statechart.TestHistoryBuilder.Twin;
import dev.jagt.statechart.TestIrpBuilder.Ev;
import dev.jagt.statechart.TestIrpBuilder.Node;
import dev.jagt.statechart.TestIrpBuilder.Peer;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class StatechartScxmlConformanceTest {

  @Nested
  class EntryAndInitialStates {
    @Test
    void irp355EntersTheFirstStateInDocumentOrderWithoutAnInitial() {
      Statechart<Ev, String, String> chart =
          TestIrpBuilder.skeleton().states().region(NODE, TestIrpBuilder.finals()).build();

      assertThat(chart.initial().toPlain()).containsExactly(Map.entry("node", "S01"));
    }

    @Test
    void irp364EntersTheDefaultInitialChildOfTheCompoundTarget() {
      Statechart<Ev, String, String> chart =
          TestIrpBuilder.skeleton()
              .states()
              .region(NODE, Node.S0, TestIrpBuilder.finals())
              .transitions()
              .onMatching(NODE, Node.S0, "go", e -> "go".equals(e.name()))
              .to(Node.S1)
              .build();

      Macrostep<String> step = chart.step(chart.initial(), "", new Ev("go"));

      assertThat(step.configuration().toPlain()).containsExactly(Map.entry("node", "S11"));
    }

    @Test
    void irp411MakesTheStateActiveAndRunsItsOnEntry() {
      Statechart<Ev, String, String> chart =
          TestIrpBuilder.skeleton()
              .states()
              .region(NODE, Node.S0, TestIrpBuilder.finals())
              .actions()
              .onEntry(NODE, Node.S12, "enter S12")
              .build();

      Macrostep<String> step =
          chart.step(chart.configuration(Map.of("node", "S11")), "", new Ev("next"));

      assertThat(step.configuration().toPlain()).containsExactly(Map.entry("node", "S12"));
      assertThat(step.effects()).containsExactly("enter S12");
    }

    @Test
    void irp412RunsTheInitialTransitionContentAfterTheCompoundsOnEntry() {
      Statechart<Ev, String, String> chart =
          TestIrpBuilder.skeleton()
              .states()
              .region(NODE, Node.S0, TestIrpBuilder.finals())
              .actions()
              .onEntry(NODE, Node.S1, "enter S1")
              .compounds()
              .onInitial(NODE, Node.S1, "initial")
              .actions()
              .onEntry(NODE, Node.S11, "enter S11")
              .transitions()
              .onMatching(NODE, Node.S0, "go", e -> "go".equals(e.name()))
              .to(Node.S1)
              .build();

      Macrostep<String> step = chart.step(chart.initial(), "", new Ev("go"));

      assertThat(step.effects()).containsExactly("enter S1", "initial", "enter S11");
    }

    @Test
    void irp413StartsInTheStateTheInitialAttributeNames() {
      Statechart<Ev, String, String> chart =
          TestIrpBuilder.skeleton()
              .states()
              .region(NODE, Node.S1, TestIrpBuilder.finals())
              .transitions()
              .onMatching(NODE, Node.S1, "back", e -> "back".equals(e.name()))
              .to(Node.S0)
              .build();

      assertThat(chart.initial().toPlain()).containsExactly(Map.entry("node", "S11"));
    }
  }

  @Nested
  class DoneAndFinal {
    @Test
    void irp372RaisesDoneForTheParentAfterTheFinalChildsOnEntry() {
      Statechart<Ev, String, String> chart =
          TestIrpBuilder.skeleton()
              .states()
              .region(NODE, Node.S0, Set.of(Node.PASS, Node.FAIL, Node.S12))
              .completion(done ->
                  new Ev(done instanceof Completed.OfState s ? "done." + s.state() : "chart"))
              .actions()
              .onEntry(NODE, Node.S12, "enter S12")
              .transitions()
              .onMatching(NODE, Node.S1, "done.S1", e -> "done.S1".equals(e.name()))
              .emit("done")
              .to(Node.PASS)
              .build();

      Macrostep<String> step =
          chart.step(chart.configuration(Map.of("node", "S11")), "", new Ev("next"));

      assertThat(step.effects()).containsExactly("enter S12", "done");
      assertThat(step.configuration().toPlain()).containsExactly(Map.entry("node", "PASS"));
    }

    @Test
    void irp416RaisesDoneForCompoundWhoseEventlessTransitionEntersItsFinalChild() {
      Statechart<Ev, String, String> chart =
          TestIrpBuilder.skeleton()
              .states()
              .region(NODE, Node.S0, Set.of(Node.PASS, Node.FAIL, Node.S02))
              .completion(done ->
                  new Ev(done instanceof Completed.OfState s ? "done." + s.state() : "chart"))
              .transitions()
              .onMatching(NODE, Node.S1, "go", e -> "go".equals(e.name()))
              .to(Node.S0)
              .transitions()
              .always(NODE, Node.S01)
              .to(Node.S02)
              .transitions()
              .onMatching(NODE, Node.S0, "done.S0", e -> "done.S0".equals(e.name()))
              .to(Node.PASS)
              .build();

      Macrostep<String> step =
          chart.step(chart.configuration(Map.of("node", "S11")), "", new Ev("go"));

      assertThat(step.configuration().toPlain()).containsExactly(Map.entry("node", "PASS"));
    }
  }

  @Nested
  class EntryHandlerOrdering {
    @Test
    void irp375RunsOnEntryHandlersInDocumentOrder() {
      Statechart<Ev, String, String> chart =
          TestIrpBuilder.skeleton()
              .states()
              .region(NODE, Node.S0, TestIrpBuilder.finals())
              .actions()
              .onEntry(NODE, Node.S01, "first")
              .actions()
              .onEntry(NODE, Node.S01, "second")
              .transitions()
              .onMatching(NODE, Node.S02, "back", e -> "back".equals(e.name()))
              .to(Node.S01)
              .build();

      Macrostep<String> step =
          chart.step(chart.configuration(Map.of("node", "S02")), "", new Ev("back"));

      assertThat(step.effects()).containsExactly("first", "second");
    }

    @Test
    void irp376TreatsEachOnEntryHandlerAsItsOwnBlock() {
      Statechart<Ev, String, String> chart =
          TestIrpBuilder.skeleton()
              .states()
              .region(NODE, Node.S0, TestIrpBuilder.finals())
              .actions()
              .onEntry(NODE, Node.S1, "same")
              .actions()
              .onEntry(NODE, Node.S1, "same")
              .build();

      Macrostep<String> step = chart.step(chart.initial(), "", new Ev("enter1"));

      assertThat(step.effects()).containsExactly("same", "same");
    }
  }

  @Nested
  class ExitAndTransitionOrder {
    @Test
    void irp377RunsOnExitHandlersInDocumentOrder() {
      Statechart<Ev, String, String> chart =
          TestIrpBuilder.skeleton()
              .states()
              .region(NODE, Node.S0, TestIrpBuilder.finals())
              .actions()
              .onExit(NODE, Node.S01, "first")
              .actions()
              .onExit(NODE, Node.S01, "second")
              .build();

      Macrostep<String> step = chart.step(chart.initial(), "", new Ev("next"));

      assertThat(step.effects()).containsExactly("first", "second");
    }

    @Test
    void irp378TreatsEachOnExitHandlerAsItsOwnBlock() {
      Statechart<Ev, String, String> chart =
          TestIrpBuilder.skeleton()
              .states()
              .region(NODE, Node.S0, TestIrpBuilder.finals())
              .actions()
              .onExit(NODE, Node.S01, "same")
              .actions()
              .onExit(NODE, Node.S01, "same")
              .build();

      Macrostep<String> step = chart.step(chart.initial(), "", new Ev("next"));

      assertThat(step.effects()).containsExactly("same", "same");
    }

    @Test
    void irp404ExitsTheExitSetChildrenFirst() {
      Statechart<Ev, String, String> chart =
          TestIrpBuilder.skeleton()
              .states()
              .region(NODE, Node.S0, TestIrpBuilder.finals())
              .transitions()
              .onMatching(NODE, Node.S0, "go", e -> "go".equals(e.name()))
              .to(Node.S1)
              .actions()
              .onExit(NODE, Node.S01, "exit S01")
              .actions()
              .onExit(NODE, Node.S0, "exit S0")
              .build();

      Macrostep<String> step = chart.step(chart.initial(), "", new Ev("go"));

      assertThat(step.effects()).containsExactly("exit S01", "exit S0");
    }

    @Test
    void irp405RunsTransitionContentAfterTheExits() {
      Statechart<Ev, String, String> chart =
          TestIrpBuilder.skeleton()
              .states()
              .region(NODE, Node.S0, TestIrpBuilder.finals())
              .actions()
              .onExit(NODE, Node.S01, "exit")
              .transitions()
              .onMatching(NODE, Node.S0, "go", e -> "go".equals(e.name()))
              .emit("act")
              .to(Node.S1)
              .build();

      Macrostep<String> step = chart.step(chart.initial(), "", new Ev("go"));

      assertThat(step.effects()).containsExactly("exit", "act");
    }

    @Test
    void irp406EntersTheEntrySetAfterTransitionContent() {
      Statechart<Ev, String, String> chart =
          TestIrpBuilder.skeleton()
              .transitions()
              .onMatching(NODE, Node.S0, "go", e -> "go".equals(e.name()))
              .emit("act")
              .to(Node.S1)
              .states()
              .region(NODE, Node.S0, TestIrpBuilder.finals())
              .actions()
              .onEntry(NODE, Node.S1, "enter S1")
              .actions()
              .onEntry(NODE, Node.S11, "enter S11")
              .build();

      Macrostep<String> step = chart.step(chart.initial(), "", new Ev("go"));

      assertThat(step.effects()).containsExactly("act", "enter S1", "enter S11");
    }

    @Test
    void irp407RunsTheOnExitContentOfTheStateLeft() {
      Statechart<Ev, String, String> chart =
          TestIrpBuilder.skeleton()
              .states()
              .region(NODE, Node.S0, TestIrpBuilder.finals())
              .actions()
              .onExit(NODE, Node.S11, "exit S11")
              .build();

      Macrostep<String> step =
          chart.step(chart.configuration(Map.of("node", "S11")), "", new Ev("next"));

      assertThat(step.effects()).containsExactly("exit S11");
    }
  }

  @Nested
  class TransitionSelection {
    @Test
    void irp403aPrefersTheChildsFirstMatchAndFallsBackToTheParent() {
      Statechart<Ev, String, String> chart =
          TestIrpBuilder.skeleton()
              .states()
              .region(NODE, Node.S0, TestIrpBuilder.finals())
              .transitions()
              .onMatching(NODE, Node.S0, "event1", e -> "event1".equals(e.name()))
              .to(Node.FAIL)
              .transitions()
              .onMatching(NODE, Node.S0, "event2", e -> "event2".equals(e.name()))
              .to(Node.PASS)
              .transitions()
              .onMatching(NODE, Node.S01, "event1", e -> "event1".equals(e.name()))
              .to(Node.S02)
              .transitions()
              .onMatching(NODE, Node.S01, "any", _ -> true)
              .to(Node.FAIL)
              .transitions()
              .onMatching(NODE, Node.S02, "event1", e -> "event1".equals(e.name()))
              .to(Node.FAIL)
              .transitions()
              .onMatching(NODE, Node.S02, "event2", e -> "event2".equals(e.name()))
              .when((_, _) -> false)
              .to(Node.FAIL)
              .build();

      Macrostep<String> first = chart.step(chart.initial(), "", new Ev("event1"));
      Macrostep<String> second = chart.step(first.configuration(), "", new Ev("event2"));

      assertThat(first.configuration().toPlain()).containsExactly(Map.entry("node", "S02"));
      assertThat(second.configuration().toPlain()).containsExactly(Map.entry("node", "PASS"));
    }

    @Test
    void irp503TargetlessTransitionDoesNotExitItsSource() {
      Statechart<Ev, String, String> chart =
          TestIrpBuilder.skeleton()
              .actions()
              .onExit(NODE, Node.S02, "exit")
              .actions()
              .raiseOnEntry(NODE, Node.S02, new Ev("foo"))
              .transitions()
              .onMatching(NODE, Node.S02, "foo", e -> "foo".equals(e.name()))
              .emit("act")
              .internal()
              .states()
              .region(NODE, Node.S01, TestIrpBuilder.finals())
              .build();

      Macrostep<String> step = chart.step(chart.initial(), "", new Ev("next"));

      assertThat(step.effects()).containsExactly("act");
    }

    @Test
    void irp505InternalTransitionIntoDescendantKeepsItsSourceEntered() {
      Statechart<Ev, String, String> chart =
          TestIrpBuilder.skeleton()
              .states()
              .region(NODE, Node.S0, TestIrpBuilder.finals())
              .actions()
              .onExit(NODE, Node.S1, "exit S1")
              .actions()
              .onExit(NODE, Node.S11, "exit S11")
              .actions()
              .raiseOnEntry(NODE, Node.S1, new Ev("foo"))
              .transitions()
              .onMatching(NODE, Node.S1, "foo", e -> "foo".equals(e.name()))
              .emit("act")
              .within(Node.S11)
              .build();

      Macrostep<String> step = chart.step(chart.initial(), "", new Ev("enter1"));

      assertThat(step.effects()).containsExactly("exit S11", "act");
    }

    @Test
    void irp506AnInternalTransitionToItsOwnSourceBehavesAsExternal() {
      Statechart<Ev, String, String> chart =
          TestIrpBuilder.skeleton()
              .states()
              .region(NODE, Node.S0, TestIrpBuilder.finals())
              .actions()
              .onExit(NODE, Node.S0, "exit S0")
              .actions()
              .onExit(NODE, Node.S01, "exit S01")
              .actions()
              .raiseOnEntry(NODE, Node.S1, new Ev("foo"))
              .transitions()
              .always(NODE, Node.S1)
              .to(Node.S0)
              .transitions()
              .onMatching(NODE, Node.S0, "foo", e -> "foo".equals(e.name()))
              .emit("act")
              .within(Node.S0)
              .build();

      Macrostep<String> step = chart.step(chart.initial(), "", new Ev("enter1"));

      assertThat(step.effects())
          .containsExactly("exit S01", "exit S0", "exit S01", "exit S0", "act");
    }

    @Test
    void irp396TakesTheFirstTransitionInDocumentOrderForRaisedEvent() {
      Statechart<Ev, String, String> chart =
          TestIrpBuilder.skeleton()
              .states()
              .region(NODE, Node.S0, TestIrpBuilder.finals())
              .actions()
              .raiseOnEntry(NODE, Node.S1, new Ev("foo"))
              .transitions()
              .onMatching(NODE, Node.S1, "foo", e -> "foo".equals(e.name()))
              .to(Node.PASS)
              .transitions()
              .onMatching(NODE, Node.S1, "foo", e -> "foo".equals(e.name()))
              .to(Node.FAIL)
              .build();

      Macrostep<String> step = chart.step(chart.initial(), "", new Ev("enter1"));

      assertThat(step.configuration().toPlain()).containsExactly(Map.entry("node", "PASS"));
    }

    @Test
    void irp419TakesEventlessTransitionBeforeRaisedEvent() {
      Statechart<Ev, String, String> chart =
          TestIrpBuilder.skeleton()
              .states()
              .region(NODE, Node.S0, TestIrpBuilder.finals())
              .actions()
              .raiseOnEntry(NODE, Node.S02, new Ev("internalEvent"))
              .transitions()
              .onMatching(NODE, Node.S02, "any", _ -> true)
              .to(Node.FAIL)
              .transitions()
              .always(NODE, Node.S02)
              .to(Node.PASS)
              .build();

      Macrostep<String> step = chart.step(chart.initial(), "", new Ev("next"));

      assertThat(step.configuration().toPlain()).containsExactly(Map.entry("node", "PASS"));
    }

    @Test
    void irp421DropsRaisedEventsNoTransitionTakesUntilOneIs() {
      Statechart<Ev, String, String> chart =
          TestIrpBuilder.skeleton()
              .states()
              .region(NODE, Node.S0, TestIrpBuilder.finals())
              .actions()
              .raiseOnEntry(NODE, Node.S1, new Ev("internalEvent1"))
              .actions()
              .raiseOnEntry(NODE, Node.S1, new Ev("internalEvent2"))
              .actions()
              .raiseOnEntry(NODE, Node.S1, new Ev("internalEvent3"))
              .actions()
              .raiseOnEntry(NODE, Node.S1, new Ev("internalEvent4"))
              .transitions()
              .onMatching(NODE, Node.S11, "internalEvent3", e -> "internalEvent3".equals(e.name()))
              .to(Node.S12)
              .transitions()
              .onMatching(NODE, Node.S12, "internalEvent4", e -> "internalEvent4".equals(e.name()))
              .to(Node.PASS)
              .build();

      Macrostep<String> step = chart.step(chart.initial(), "", new Ev("enter1"));

      assertThat(step.configuration().toPlain()).containsExactly(Map.entry("node", "PASS"));
    }

    @Test
    void irp423IgnoresExternalEventsNoTransitionTakesUntilOneIs() {
      Statechart<Ev, String, String> chart =
          TestIrpBuilder.skeleton()
              .states()
              .region(NODE, Node.S0, TestIrpBuilder.finals())
              .actions()
              .raiseOnEntry(NODE, Node.S02, new Ev("internalEvent"))
              .transitions()
              .onMatching(NODE, Node.S02, "internalEvent", e -> "internalEvent".equals(e.name()))
              .to(Node.S12)
              .transitions()
              .onMatching(NODE, Node.S02, "any", _ -> true)
              .to(Node.FAIL)
              .transitions()
              .onMatching(NODE, Node.S12, "externalEvent2", e -> "externalEvent2".equals(e.name()))
              .to(Node.PASS)
              .transitions()
              .onMatching(NODE, Node.S12, "internalEvent", e -> "internalEvent".equals(e.name()))
              .to(Node.FAIL)
              .build();

      Macrostep<String> entered = chart.step(chart.initial(), "", new Ev("next"));
      Macrostep<String> ignored = chart.step(entered.configuration(), "", new Ev("externalEvent1"));
      Macrostep<String> taken = chart.step(ignored.configuration(), "", new Ev("externalEvent2"));

      assertThat(ignored.configuration().toPlain()).containsExactly(Map.entry("node", "S12"));
      assertThat(taken.configuration().toPlain()).containsExactly(Map.entry("node", "PASS"));
    }
  }

  @Nested
  class RaisedEventsAndHalt {
    @Test
    void irp144RunsRaisedEventsInTheOrderTheyWereRaised() {
      Statechart<Ev, String, String> chart =
          TestIrpBuilder.skeleton()
              .states()
              .region(NODE, Node.S0, TestIrpBuilder.finals())
              .actions()
              .raiseOnEntry(NODE, Node.S02, new Ev("foo"))
              .actions()
              .raiseOnEntry(NODE, Node.S02, new Ev("bar"))
              .transitions()
              .onMatching(NODE, Node.S02, "foo", e -> "foo".equals(e.name()))
              .to(Node.S11)
              .transitions()
              .onMatching(NODE, Node.S02, "any", _ -> true)
              .to(Node.FAIL)
              .transitions()
              .onMatching(NODE, Node.S11, "bar", e -> "bar".equals(e.name()))
              .to(Node.PASS)
              .transitions()
              .onMatching(NODE, Node.S11, "any", _ -> true)
              .to(Node.FAIL)
              .build();

      Macrostep<String> step = chart.step(chart.initial(), "", new Ev("next"));

      assertThat(step.configuration().toPlain()).containsExactly(Map.entry("node", "PASS"));
    }

    @Test
    void irp415HaltsOnEnteringFinalStateOfTheChart() {
      Statechart<Ev, String, String> chart =
          TestIrpBuilder.skeleton().states().region(NODE, Node.S0, TestIrpBuilder.finals()).build();

      Macrostep<String> step =
          chart.step(chart.configuration(Map.of("node", "S11")), "", new Ev("end"));

      assertThat(step.configuration().toPlain()).containsExactly(Map.entry("node", "PASS"));
      assertThat(step.halted()).isTrue();
    }
  }

  @Nested
  class HistoryAndActiveQueries {
    @Test
    void irp436ReadsInAcrossParallelRegions() {
      Statechart<Ev, String, String> chart =
          TestIrpBuilder.skeleton()
              .transitions()
              .onMatching(NODE, Node.S0, "any", _ -> true)
              .when((active, _) -> active.in(PEER, Peer.S1))
              .to(Node.FAIL)
              .transitions()
              .onMatching(NODE, Node.S0, "any", _ -> true)
              .when((active, _) -> active.in(PEER, Peer.PS1))
              .to(Node.PASS)
              .transitions()
              .onMatching(PEER, Peer.PS1, "swap", e -> "swap".equals(e.name()))
              .to(Peer.S1)
              .transitions()
              .onMatching(PEER, Peer.S1, "swap", e -> "swap".equals(e.name()))
              .to(Peer.PS1)
              .states()
              .region(NODE, Node.S0, TestIrpBuilder.finals())
              .states()
              .region(PEER, Peer.PS1)
              .build();

      Macrostep<String> step = chart.step(chart.initial(), "", new Ev("go"));

      assertThat(step.configuration().toPlain()).containsEntry("node", "PASS");
    }

    @Test
    void inHoldsForAnAncestorOfTheActiveLeafEvenInTheTransitionsOwnRegion() {
      Statechart<Ev, String, String> chart =
          TestIrpBuilder.skeleton()
              .states()
              .region(NODE, Node.S0, TestIrpBuilder.finals())
              .transitions()
              .onMatching(NODE, Node.S11, "go", e -> "go".equals(e.name()))
              .when((active, _) -> active.in(NODE, Node.S1))
              .to(Node.S12)
              .build();

      Macrostep<String> step =
          chart.step(chart.configuration(Map.of("node", "S11")), "", new Ev("go"));

      assertThat(step.configuration().toPlain()).containsExactly(Map.entry("node", "S12"));
    }

    @Test
    void irp387EntersTheDefaultOfTheHistoryWhoseParentWasNeverVisited() {
      RegionId<Twin> twin = new RegionId<>("twin", Twin.class);
      Statechart<Ev, String, String> chart =
          Statechart.<Ev, String, String>builder()
              .states()
              .region(twin, Twin.S3, Set.of(Twin.PASS))
              .compounds()
              .compound(twin, Twin.S0, Twin.S01, Twin.S01, Twin.S02)
              .compounds()
              .compound(twin, Twin.S1, Twin.S11, Twin.S11, Twin.S12)
              .compounds()
              .compound(twin, Twin.S01, Twin.S011, Twin.S011)
              .compounds()
              .compound(twin, Twin.S02, Twin.S021, Twin.S021, Twin.S022)
              .compounds()
              .compound(twin, Twin.S11, Twin.S111, Twin.S111)
              .compounds()
              .compound(twin, Twin.S12, Twin.S121, Twin.S121, Twin.S122)
              .compounds()
              .history(twin, Twin.S0, History.SHALLOW, Twin.S01)
              .compounds()
              .history(twin, Twin.S0, History.DEEP, Twin.S022)
              .compounds()
              .history(twin, Twin.S1, History.SHALLOW, Twin.S11)
              .compounds()
              .history(twin, Twin.S1, History.DEEP, Twin.S122)
              .actions()
              .raiseOnEntry(twin, Twin.S011, new Ev("enteringS011"))
              .actions()
              .raiseOnEntry(twin, Twin.S122, new Ev("enteringS122"))
              .transitions()
              .onMatching(twin, Twin.S0, "enteringS011", e -> "enteringS011".equals(e.name()))
              .to(Twin.S4)
              .transitions()
              .onMatching(twin, Twin.S1, "enteringS122", e -> "enteringS122".equals(e.name()))
              .to(Twin.PASS)
              .transitions()
              .always(twin, Twin.S3)
              .toHistory(Twin.S0, History.SHALLOW)
              .transitions()
              .always(twin, Twin.S4)
              .toHistory(Twin.S1, History.DEEP)
              .build();

      Macrostep<String> step = chart.step(chart.initial(), "", new Ev("start"));

      assertThat(step.configuration().toPlain()).containsExactly(Map.entry("twin", "PASS"));
    }

    @Test
    void irp388ResumesTheStoredConfigurationOfTheVisitedHistoryParent() {
      Statechart<Ev, String, String> chart = TestHistoryBuilder.deepThenShallow();

      Macrostep<String> step = chart.step(chart.initial(), "", new Ev("first"));

      assertThat(step.configuration().toPlain()).containsExactly(Map.entry("place", "PASS"));
    }
  }
}
