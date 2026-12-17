package dev.jagt.orchestrator.stand;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(DynamicFailureWatch.class)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ServerStandTest {

  private static final String OFF_REFERENCE =
      "budgets are judged on the idle reference machine; -Pbudgets=true enables them";
  private static final String JSON = "application/json";
  private static final String TOOLS = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}";
  private static final String SCREEN = "/api/tasks/screen?task=fix-the-widget";

  private ServerRun server;

  @BeforeAll
  void startsJagtFromTheShippedServerStarter() throws IOException {
    server = ServerRun.start("server");
  }

  @AfterAll
  void removesEverythingTheRunMade(DynamicFailureWatch watch) throws IOException {
    if (!watch.failed()) {
      server.passed();
    }
    server.close();
  }

  @TestFactory
  @Order(1)
  Stream<DynamicTest> theShippedStarterMeetsItsBudgets() {
    LongSupplier oneCall =
        () -> {
          long begun = System.nanoTime();
          server.board().probe().status("/state");
          return System.nanoTime() - begun;
        };
    LongSupplier p95 =
        () ->
            IntStream.range(0, 50)
                .mapToLong(_ -> oneCall.getAsLong())
                .sorted()
                .skip(47)
                .findFirst()
                .orElseThrow();
    LongSupplier medianP95 =
        () ->
            IntStream.range(0, 5)
                .mapToLong(_ -> p95.getAsLong())
                .sorted()
                .skip(2)
                .findFirst()
                .orElseThrow();
    Path timings = Path.of(System.getProperty("stand.timings", "build/stand/timings.json"));
    return Stream.of(
        dynamicTest(
            "appStartsWithinTheBudgetWhenTheEngineStartsIt",
            () -> {
              assumeTrue(Boolean.getBoolean("stand.budgets"), OFF_REFERENCE);
              String log = server.engine().inspection().log();
              double seconds =
                  Double.parseDouble(log.replaceAll("(?s).*process running for ([0-9.]+).*", "$1"));

              assertThat(Duration.ofMillis(Math.round(seconds * 1000)))
                  .isLessThanOrEqualTo(StandTimings.READY_BUDGET);
            }),
        dynamicTest(
            "stateAnswersWithinTheBudgetAtTheNinetyFifthPercentileOverFiftySequentialCalls",
            () -> {
              assumeTrue(Boolean.getBoolean("stand.budgets"), OFF_REFERENCE);

              assertThat(Duration.ofNanos(p95.getAsLong()))
                  .isLessThanOrEqualTo(StandTimings.STATE_P95_BUDGET);
            }),
        dynamicTest(
            "startupAndStateP95AreRecordedWhateverTheBudgetsSay",
            () -> {
              String log = server.engine().inspection().log();
              double seconds =
                  Double.parseDouble(log.replaceAll("(?s).*process running for ([0-9.]+).*", "$1"));
              double medianP95Millis = medianP95.getAsLong() / 1_000_000.0;

              StandTimings.standard().write(timings, seconds, medianP95Millis);

              assertThat(medianP95Millis).isPositive();
            }));
  }

  @TestFactory
  @Order(2)
  Stream<DynamicTest> theShippedStarterServesTheBoard() {
    Supplier<String> taskStatus =
        () -> server.board().state().path("tasks").path("fix-the-widget").path("status").asString();
    Supplier<String> gitDir =
        () -> server.engine().inspection().data().resolve("projects/my-project/.git").toString();
    Supplier<String> screen = () -> server.board().probe().text(SCREEN);
    return Stream.of(
        dynamicTest(
            "taskReachesReviewWhenAgentWorksOnTheClonedProject",
            () -> {
              server.board().create("my-project", "fix the widget");

              await()
                  .atMost(WaitCeiling.LIMIT)
                  .ignoreExceptions()
                  .untilAsserted(() -> assertThat(taskStatus.get()).isEqualTo("REVIEW_PENDING"));
              assertThat(server.engine().inspection().exec("test", "-d", gitDir.get()).exit())
                  .isZero();
            }),
        dynamicTest(
            "diffShowsTheAgentsChangeWhenTaskIsInReview",
            () ->
                assertThat(server.board().probe().text("/api/tasks/diff?task=fix-the-widget"))
                    .contains("+changed")),
        dynamicTest(
            "boardAndApiRefuseWhenNoLoginWasMade",
            () -> {
              int page = server.board().probe().anonymously("/state", Map.of(), null);
              int api = server.board().probe().anonymously("/api/jobs", Map.of(), null);

              assertThat(page).isEqualTo(302);
              assertThat(api).isEqualTo(401);
            }),
        dynamicTest(
            "boardAndApiAnswerWhenLoggedInByPassword",
            () -> {
              int state = server.board().probe().status("/state");
              int api = server.board().probe().status("/api/jobs");

              assertThat(state).isEqualTo(200);
              assertThat(api).isEqualTo(200);
            }),
        dynamicTest(
            "sessionTabShowsTheAgentAndOneLineReachesIt",
            () -> {
              await()
                  .atMost(WaitCeiling.LIMIT)
                  .untilAsserted(() -> assertThat(screen.get()).contains("agent ready"));
              server.board().say("fix-the-widget", "hello agent");

              await()
                  .atMost(WaitCeiling.LIMIT)
                  .untilAsserted(() -> assertThat(screen.get()).contains("got: hello agent"));
            }));
  }

  @TestFactory
  @Order(3)
  Stream<DynamicTest> theShippedStarterGuardsItsCommandsAndItsMcpEndpoint() {
    Supplier<String> worktree =
        () -> server.engine().inspection().data().resolve("tasks/fix-the-widget").toString();
    Supplier<String> token =
        () ->
            server
                .engine()
                .inspection()
                .exec(
                    "cat",
                    server.engine().inspection().data().resolve("jagt/master-token").toString())
                .output()
                .strip();
    return Stream.of(
        dynamicTest(
            "stopHaltsWorkAndLiftResumesIt",
            () -> {
              String stopped = server.board().probe().command("/api/commands/stop");
              String again = server.board().probe().command("/api/commands/stop");
              String lifted = server.board().probe().command("/api/commands/unstop");
              String liftedTwice = server.board().probe().command("/api/commands/unstop");
              assertThat(stopped).contains("stopped:");
              assertThat(again).contains("already stopped");
              assertThat(lifted).contains("stop lifted");
              assertThat(liftedTwice).contains("was not stopped");
            }),
        dynamicTest(
            "mcpIsRefusedWithOnlyTheWorktreeHeaderFromOutsideTheEngine",
            () -> {
              int status =
                  server
                      .engine()
                      .fromOutside(
                          "/mcp",
                          Map.of("Content-Type", JSON, "X-Working-Directory", worktree.get()),
                          TOOLS);
              assertThat(status).isEqualTo(401);
            }),
        dynamicTest(
            "mcpIsServedWithTheMasterTokenFromOutsideTheEngine",
            () -> {
              int status =
                  server
                      .engine()
                      .fromOutside(
                          "/mcp",
                          Map.of("Content-Type", JSON, "X-Jagt-Master", token.get()),
                          TOOLS);
              assertThat(status).isEqualTo(200);
            }),
        dynamicTest(
            "passwordHashFromTheFileSecretIsNotLogged",
            () -> {
              String hash = Files.readString(server.root().resolve("password-hash"));

              assertThat(server.engine().inspection().log()).doesNotContain(hash);
            }));
  }
}
