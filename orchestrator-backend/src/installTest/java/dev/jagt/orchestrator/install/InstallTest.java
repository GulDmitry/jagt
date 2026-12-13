package dev.jagt.orchestrator.install;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class InstallTest {

  private static final Logger LOG = LoggerFactory.getLogger(InstallTest.class);
  private static final Duration WAIT_CEILING = Duration.ofMinutes(5);

  @TempDir private static Path work;

  private final AtomicReference<String> latest = new AtomicReference<>("0.0.1");
  private ReleaseFeedModel feed;
  private Path log;
  private Path home;
  private ProcessBuilder install;
  private ProcessBuilder launch;
  private final AtomicReference<Process> launcher = new AtomicReference<>();
  private final HttpClient http = HttpClient.newHttpClient();
  private Callable<Boolean> answersState;
  private Callable<Boolean> offersUpgrade;
  private Callable<Boolean> startupCheckDone;
  private Callable<Object> releaseCheck;
  private Callable<Object> upgrade;
  private Callable<String> currentVersion;
  private String expectedCurrent;

  @BeforeAll
  void layOutTheFeedTheInstallerAndTheLauncher() throws Exception {
    Path jar = Path.of(System.getProperty("install.jar"));
    boolean windows = System.getProperty("os.name").startsWith("Windows");
    feed = new ReleaseFeedModel(jar, latest, work, windows);
    feed.start();

    log = work.resolve("run.log");
    home = work.resolve("install");
    Path stubs = Files.createDirectories(work.resolve("stubs"));
    Files.writeString(stubs.resolve("gh"), "#!/bin/sh\nexit 0\n");
    Files.writeString(stubs.resolve("gh.cmd"), "@exit /b 0\r\n");
    stubs.resolve("gh").toFile().setExecutable(true);
    Path repo = Path.of(System.getProperty("install.repo"));
    List<String> installer =
        windows
            ? List.of("pwsh", "-NoProfile", "-File", repo.resolve("install.ps1").toString())
            : List.of("sh", repo.resolve("install.sh").toString());

    int port;
    try (ServerSocket free = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
      port = free.getLocalPort();
    }

    String feedUrl = feed.url();
    install = new ProcessBuilder(installer);
    install.environment().put("JAGT_VERSION", "0.0.1");
    install.environment().put("JAGT_INSTALL_FEED", feedUrl);
    install.environment().put("JAGT_INSTALL_JRE_FEED", feedUrl + "/jre");
    install.environment().put("JAGT_HOME", home.toString());
    Path bin = work.resolve("bin");
    install.environment().put("JAGT_BIN", bin.toString());
    String path = stubs + System.getProperty("path.separator") + System.getenv("PATH");
    install.environment().put("PATH", path);
    install
        .redirectErrorStream(true)
        .redirectOutput(ProcessBuilder.Redirect.appendTo(log.toFile()));

    Path launcherFile = bin.resolve(windows ? "jagt.cmd" : "jagt");
    List<String> start =
        windows
            ? List.of("cmd.exe", "/c", launcherFile.toString())
            : List.of(launcherFile.toString());

    launch =
        new ProcessBuilder(
            Stream.concat(
                    start.stream(),
                    Stream.of(
                        "--server.port=" + port,
                        "--orchestrator.terminal=none",
                        "--orchestrator.startup-checks=false"))
                .toList());
    launch.environment().remove("ORCHESTRATOR_ROOT");
    launch.environment().remove("ORCHESTRATOR_CONFIG_FILE");
    launch.environment().put("JAGT_INSTALL_FEED", feedUrl);
    launch.environment().put("JAGT_HOME", home.toString());
    launch.environment().put("JAGT_BIN", bin.toString());
    launch.environment().put("PATH", path);
    launch.environment().put("JAGT__orchestrator__releaseFeed__url", feedUrl);
    launch.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.appendTo(log.toFile()));

    String api = "http://127.0.0.1:" + port;
    answersState =
        () ->
            http.send(
                        HttpRequest.newBuilder(URI.create(api + "/state")).build(),
                        HttpResponse.BodyHandlers.discarding())
                    .statusCode()
                == 200;
    offersUpgrade =
        () ->
            http.send(
                    HttpRequest.newBuilder(URI.create(api + "/api/commands")).build(),
                    HttpResponse.BodyHandlers.ofString())
                .body()
                .contains("\"upgrade\"");
    startupCheckDone =
        () ->
            http.send(
                    HttpRequest.newBuilder(URI.create(api + "/api/commands/jobs")).build(),
                    HttpResponse.BodyHandlers.ofString())
                .body()
                .lines()
                .anyMatch(line -> line.matches("^ +releasecheck .* ran .*"));
    releaseCheck =
        () ->
            http.send(
                HttpRequest.newBuilder(URI.create(api + "/api/commands/run?about=releasecheck"))
                    .header("Origin", api)
                    .POST(HttpRequest.BodyPublishers.noBody())
                    .build(),
                HttpResponse.BodyHandlers.discarding());
    upgrade =
        () ->
            http.send(
                HttpRequest.newBuilder(URI.create(api + "/api/commands/upgrade"))
                    .header("Origin", api)
                    .POST(HttpRequest.BodyPublishers.noBody())
                    .build(),
                HttpResponse.BodyHandlers.discarding());
    currentVersion =
        windows
            ? () -> Files.readString(home.resolve("current")).strip()
            : () -> Files.readSymbolicLink(home.resolve("current")).toString();
    expectedCurrent = windows ? "0.0.2" : "versions/0.0.2";
  }

  @AfterAll
  void endEverythingTheRunStarted() throws Exception {
    try {
      List<ProcessHandle> started =
          Stream.concat(
                  Stream.ofNullable(launcher.get()).flatMap(Process::descendants),
                  ProcessHandle.allProcesses()
                      .filter(each ->
                          each.info()
                              .commandLine()
                              .or(each.info()::command)
                              .orElse("")
                              .contains(work.toString())))
              .toList();
      started.forEach(ProcessHandle::destroyForcibly);
      Stream.ofNullable(launcher.get()).forEach(Process::destroyForcibly);
      await().atMost(WAIT_CEILING).until(() -> started.stream().noneMatch(ProcessHandle::isAlive));
      if (log != null && Files.isRegularFile(log)) {
        List<String> lines = Files.readAllLines(log);
        LOG.atInfo()
            .addKeyValue(
                "tail",
                String.join("\n", lines.subList(Math.max(0, lines.size() - 60), lines.size())))
            .log("launcher log tailed");
      }
    } finally {
      if (feed != null) {
        feed.stop();
      }
    }
  }

  @Test
  @Order(1)
  void installsTheFirstReleaseAndStartsItUnderTheLauncher() throws Exception {
    Process installed = install.start();
    assertThat(installed.waitFor(Duration.ofMinutes(10))).isTrue();
    assertThat(installed.exitValue()).isZero();

    launcher.set(launch.start());

    await()
        .atMost(WAIT_CEILING)
        .pollInterval(Duration.ofSeconds(1))
        .ignoreExceptions()
        .until(answersState);
    assertThat(home.resolve("versions/0.0.1/jagt.jar")).isRegularFile();
    assertThat(work.resolve("bin")).isDirectoryContaining("glob:**/jagt*");
    assertThat(home.resolve("jagt.desktop.yml.dist")).isRegularFile();
    assertThat(home.resolve("roles/session/brief.md.dist")).isRegularFile();
    assertThat(home.resolve("jagt.yml")).doesNotExist();
  }

  @Test
  @Order(2)
  void keepsTheNewerReleaseBesideTheFirstAndUpgradesThroughTheBoardsCommand() throws Exception {
    await().atMost(WAIT_CEILING).ignoreExceptions().until(startupCheckDone);
    latest.set("0.0.2");
    releaseCheck.call();
    await()
        .atMost(WAIT_CEILING)
        .until(() -> Files.isRegularFile(home.resolve("versions/0.0.2/jagt.jar")));
    await().atMost(WAIT_CEILING).ignoreExceptions().until(offersUpgrade);

    upgrade.call();

    await().atMost(WAIT_CEILING).ignoreExceptions().until(() -> !offersUpgrade.call());
    await().atMost(WAIT_CEILING).ignoreExceptions().until(answersState);
    assertThat(home.resolve("versions/0.0.1/jagt.jar")).isRegularFile();
    assertThat(currentVersion.call()).isEqualTo(expectedCurrent);
  }

  @Test
  @Order(3)
  // Windows has no SIGTERM
  @DisabledOnOs(OS.WINDOWS)
  void endsTheJvmAndFreesThePortWhenTheLauncherGetsTerm() throws Exception {
    List<ProcessHandle> jvms = launcher.get().descendants().toList();
    assertThat(jvms).isNotEmpty();

    launcher.get().destroy();
    assertThat(launcher.get().waitFor(Duration.ofMinutes(1))).isTrue();

    await().atMost(WAIT_CEILING).until(() -> jvms.stream().noneMatch(ProcessHandle::isAlive));
    assertThatThrownBy(answersState::call).isInstanceOf(IOException.class);
  }
}
