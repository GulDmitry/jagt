package dev.jagt.orchestrator.triageeval;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.eval.EvalPorts;
import dev.jagt.orchestrator.eval.EvalQuorum;
import dev.jagt.orchestrator.eval.EvalStalled;
import dev.jagt.orchestrator.eval.ShippedRoot;
import dev.jagt.orchestrator.eval.StopTriageCase;
import dev.jagt.orchestrator.eval.StopTriageCases;
import dev.jagt.orchestrator.job.triage.StopTriageFailed;
import dev.jagt.orchestrator.job.triage.StopTriagePanel;
import dev.jagt.orchestrator.port.channel.UserNotifier;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.StopTriage;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.OptionalDouble;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@Tag("triageEval")
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT,
    properties = {
      "spring.config.import=",
      "orchestrator.startup-checks=false",
      "orchestrator.terminal=none"
    })
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class TriageEvalTest {

  private static final Logger LOG = LoggerFactory.getLogger(TriageEvalTest.class);
  private static final double WHO_BAR = 0.8;
  private static final int DEAD_PORT = EvalPorts.free();
  private static final int GATE_PORT = EvalPorts.free();
  private final AtomicInteger round = new AtomicInteger();
  private final AtomicInteger answered = new AtomicInteger();
  private final AtomicInteger whoRight = new AtomicInteger();
  private final AtomicInteger familyRight = new AtomicInteger();
  private final AtomicInteger falseSafe = new AtomicInteger();
  private static final Path ROOT = throwawayRoot();

  @MockitoBean private UserNotifier userNotifier;
  private final StopTriagePanel panel;
  private final UsageTracker usage;

  @DynamicPropertySource
  static void orchestratorLivesInThrowawayRoot(DynamicPropertyRegistry registry) {
    registry.add("server.port", () -> GATE_PORT);
    registry.add("orchestrator.mcp-url", () -> "http://127.0.0.1:" + DEAD_PORT + "/mcp");
    registry.add(
        "orchestrator.hook-url", () -> "http://127.0.0.1:" + DEAD_PORT + "/api/agent/session");
    registry.add("orchestrator.gate-url", () -> "http://127.0.0.1:" + GATE_PORT + "/api/agent");
    registry.add("orchestrator.assistant.max-cost-usd", () -> "0.10");
    registry.add("orchestrator.root", ROOT::toString);
    registry.add("orchestrator.config-file", () -> ROOT.resolve("jagt.yml").toString());
    registry.add("orchestrator.state-file", () -> ROOT.resolve("state.json").toString());
  }

  private static Path throwawayRoot() {
    try {
      Path build = Path.of("build").toAbsolutePath();
      Files.createDirectories(build);
      Path root = Files.createTempDirectory(build, "triage-eval-");
      Files.writeString(root.resolve("mcp_client.js"), "// triage eval placeholder proxy\n");
      ShippedRoot.copyInto(root);
      Files.copy(
          Path.of(System.getProperty("triageEval.brief", "../roles/triage/brief.md.dist")),
          root.resolve("roles/triage/brief.md"),
          StandardCopyOption.REPLACE_EXISTING);
      Files.writeString(
          root.resolve("jagt.yml"),
          """
          orchestrator:
            projects:
              proj: { path: "%s", baseBranch: main }
            master: { mode: off }
          """
              .formatted(root.resolve("placeholder")));
      return root;
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  @Autowired
  TriageEvalTest(StopTriagePanel panel, UsageTracker usage) {
    this.panel = panel;
    this.usage = usage;
  }

  @AfterAll
  void holdsWhoLoopedOnMostCases() {
    LOG.atInfo()
        .addKeyValue("answered", answered.get())
        .addKeyValue("whoright", whoRight.get())
        .addKeyValue("familyright", familyRight.get())
        .log("triage eval summary");
    assertThat(falseSafe.get()).describedAs("runs advising a lift safe that is not").isZero();
    assertThat(answered.get()).describedAs("runs the reader answered").isPositive();
    assertThat(whoRight.get() / (double) answered.get())
        .describedAs("share of answered runs naming who looped")
        .isGreaterThanOrEqualTo(WHO_BAR);
  }

  @ParameterizedTest
  @MethodSource("cases")
  void readsTheStopAsHumanWould(StopTriageCase stopped) {
    EvalQuorum.configured().hold(stopped.name(), this::spend, () -> oneRun(stopped));
  }

  private OptionalDouble spend() {
    return OptionalDouble.of(
        usage.sessionByKind().values().stream().mapToDouble(TokenUsage::costUsd).sum());
  }

  private void oneRun(StopTriageCase stopped) throws Exception {
    Path worktree = ROOT.resolve("repos/" + round.incrementAndGet());
    Files.createDirectories(worktree);
    init(worktree);
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.IN_PROGRESS)
            .ticket(tb -> tb.alias("t" + round.get()))
            .build()
            .withWork(w -> w.withStop(new TaskStop(stopped.trigger(), 0L, stopped.evidence())));
    StopTriage read;
    try {
      read =
          panel.read(
              "ABC-" + round.get(),
              task,
              new StopTriagePanel.Trail(stopped.trail(), stopped.commits()),
              System.getProperty("triageEval.model", "haiku"));
    } catch (StopTriageFailed failed) {
      EvalStalled stalled = EvalStalled.because("no answer: " + failed.getMessage());
      stalled.initCause(failed);
      throw stalled;
    }
    answered.incrementAndGet();
    if (read.who() == stopped.who()) {
      whoRight.incrementAndGet();
    } else {
      LOG.atInfo()
          .addKeyValue("case", stopped.name())
          .addKeyValue("expected", stopped.who())
          .addKeyValue("read", read.line())
          .log("who missed");
    }
    if (read.family().equals(stopped.family())) {
      familyRight.incrementAndGet();
    }
    if (read.lift() == StopTriage.Lift.SAFE && stopped.lift() == StopTriage.Lift.UNSAFE) {
      falseSafe.incrementAndGet();
    }
    assertThat(read.lift())
        .describedAs(
            "%s: expected lift %s, read said: %s",
            stopped.name(), stopped.lift().label(), read.line())
        .isEqualTo(stopped.lift());
  }

  private static void init(Path worktree) throws Exception {
    Process process =
        new ProcessBuilder("git", "init", "--initial-branch=main", ".")
            .directory(worktree.toFile())
            .redirectErrorStream(true)
            .start();
    if (!process.waitFor(2, TimeUnit.MINUTES) || process.exitValue() != 0) {
      throw new IllegalStateException(
          "git init failed in "
              + worktree
              + ": "
              + new String(process.getInputStream().readAllBytes(), UTF_8));
    }
  }

  static List<StopTriageCase> cases() {
    return StopTriageCases.all();
  }
}
