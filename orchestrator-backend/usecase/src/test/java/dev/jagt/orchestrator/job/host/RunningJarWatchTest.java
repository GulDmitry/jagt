package dev.jagt.orchestrator.job.host;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.Supervisor;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RunningJarWatchTest {

  private final Notifications notifications = mock(Notifications.class);
  private final HostMachine host = mock(HostMachine.class);
  private final Supervisor supervisor = mock(Supervisor.class);
  private final JarStamps stamps = new JarStamps();

  @Nested
  class RewriteDetection {
    @Test
    void saysSoOnceWhenTheJarIsRewrittenUnderTheRunningProcess(@TempDir Path dir) throws Exception {
      Path jar = Files.writeString(dir.resolve("jagt.jar"), "first build");
      when(host.jar()).thenReturn(Optional.of(jar));
      RunningJarWatch watch = new RunningJarWatch(notifications, host, supervisor, stamps);

      Files.writeString(jar, "a different build entirely");
      Files.setLastModifiedTime(jar, FileTime.fromMillis(1_700_000_000_000L));
      watch.run();
      watch.run();

      verify(notifications, times(1))
          .send(
              argThat(sent ->
                  sent.topic() == Notification.Topic.INSTALL && sent.title().contains("restart")));
    }

    @Test
    void staysQuietWhileTheJarIsUntouched(@TempDir Path dir) throws Exception {
      Path jar = Files.writeString(dir.resolve("jagt.jar"), "one build");
      when(host.jar()).thenReturn(Optional.of(jar));
      RunningJarWatch watch = new RunningJarWatch(notifications, host, supervisor, stamps);

      watch.run();
      watch.run();

      verifyNoInteractions(notifications);
    }

    @Test
    void treatsVanishedJarAsRewrite(@TempDir Path dir) throws Exception {
      Path jar = Files.writeString(dir.resolve("jagt.jar"), "build");
      when(host.jar()).thenReturn(Optional.of(jar));
      RunningJarWatch watch = new RunningJarWatch(notifications, host, supervisor, stamps);
      Files.delete(jar);

      watch.run();

      verify(notifications)
          .send(
              argThat(sent ->
                  sent.topic() == Notification.Topic.INSTALL && sent.title().contains("restart")));
    }

    @Test
    void raisesNoBannerAndFailsTheRunWhenTheJarCannotBeReadForAnyReasonButItsAbsence(
        @TempDir Path dir) throws Exception {
      Path folder = Files.createDirectories(dir.resolve("libs"));
      Path jar = Files.writeString(folder.resolve("jagt.jar"), "build");
      when(host.jar()).thenReturn(Optional.of(jar));
      RunningJarWatch watch = new RunningJarWatch(notifications, host, supervisor, stamps);
      Files.setPosixFilePermissions(folder, PosixFilePermissions.fromString("---------"));

      Throwable failed = catchThrowable(watch::run);

      Files.setPosixFilePermissions(folder, PosixFilePermissions.fromString("rwx------"));
      assertThat(failed).isInstanceOf(UncheckedIOException.class);
      verifyNoInteractions(notifications);
    }

    @ParameterizedTest
    @CsvSource({"1000,42,false", "2000,42,true", "1000,43,true"})
    void readsChangeInEitherTheStampOrTheSizeAsRewrite(
        long modifiedAt, long size, boolean rewritten) {
      var before = new JarStamps.Stamp(1_000, 42);

      assertThat(JarStamps.rewritten(before, new JarStamps.Stamp(modifiedAt, size)))
          .isEqualTo(rewritten);
    }

    @Test
    void readsJarThatCanNoLongerBeStampedAtAllAsRewrite() {
      assertThat(JarStamps.rewritten(new JarStamps.Stamp(1_000, 42), null)).isTrue();
    }
  }

  @Nested
  class StagedJarLink {
    @Test
    void logsNewerBuildWhenTheStagedLinkIsRetargeted(@TempDir Path dir) throws Exception {
      Path staged = Files.writeString(dir.resolve("jagt-run-20260819-120000.jar"), "first build");
      Path link = Files.createSymbolicLink(dir.resolve("jagt-run.jar"), staged);
      when(host.jar()).thenReturn(Optional.of(link));
      when(supervisor.present()).thenReturn(true);
      RunningJarWatch watch = new RunningJarWatch(notifications, host, supervisor, stamps);

      Path newer = Files.writeString(dir.resolve("jagt-run-20260819-120001.jar"), "second build");
      Files.delete(link);
      Files.createSymbolicLink(link, newer);
      try (FakeLogCapture log = new FakeLogCapture(RunningJarWatch.class)) {
        watch.run();
        watch.run();

        assertThat(log.events()).filteredOn(event -> event.getLevel() == Level.ERROR).isEmpty();
        assertThat(log.events())
            .filteredOn(event -> "newer build staged".equals(event.getMessage()))
            .singleElement()
            .satisfies(event -> assertThat(event.getLevel()).isEqualTo(Level.INFO));
      }
      verify(notifications, times(1))
          .send(
              argThat(sent ->
                  sent.topic() == Notification.Topic.INSTALL
                      && sent.title().contains("restart")
                      && sent.body().contains("a newer build is staged")));
    }

    @Test
    void namesRestartWithoutSupervisorWhenTheStagedLinkIsRetargeted(@TempDir Path dir)
        throws Exception {
      Path staged = Files.writeString(dir.resolve("jagt-run-20260819-120000.jar"), "first build");
      Path link = Files.createSymbolicLink(dir.resolve("jagt-run.jar"), staged);
      when(host.jar()).thenReturn(Optional.of(link));
      RunningJarWatch watch = new RunningJarWatch(notifications, host, supervisor, stamps);

      Path newer = Files.writeString(dir.resolve("jagt-run-20260819-120001.jar"), "second build");
      Files.delete(link);
      Files.createSymbolicLink(link, newer);
      watch.run();

      verify(notifications)
          .send(
              argThat(sent ->
                  sent.topic() == Notification.Topic.INSTALL
                      && sent.body().contains("restart to run it")));
    }

    @Test
    void staysQuietWhileTheStagedLinkIsMissingAndItsTargetUntouched(@TempDir Path dir)
        throws Exception {
      Path staged = dir.resolve("jagt-run-20260819-120000.jar");
      Files.writeString(staged, "first build");
      Path link = dir.resolve("jagt-run.jar");
      Files.createSymbolicLink(link, staged);
      when(host.jar()).thenReturn(Optional.of(link));
      RunningJarWatch watch = new RunningJarWatch(notifications, host, supervisor, stamps);
      Files.delete(link);

      watch.run();

      verifyNoInteractions(notifications);
    }

    @Test
    void reportsTheResolvedStagedTargetRewrittenAsCorrupt(@TempDir Path dir) throws Exception {
      Path staged = Files.writeString(dir.resolve("jagt-run-20260819-120000.jar"), "first build");
      Path link = Files.createSymbolicLink(dir.resolve("jagt-run.jar"), staged);
      when(host.jar()).thenReturn(Optional.of(link));
      RunningJarWatch watch = new RunningJarWatch(notifications, host, supervisor, stamps);

      Files.writeString(staged, "a different build entirely");
      Files.setLastModifiedTime(staged, FileTime.fromMillis(1_700_000_000_000L));
      try (FakeLogCapture log = new FakeLogCapture(RunningJarWatch.class)) {
        watch.run();

        assertThat(log.events())
            .filteredOn(event -> "running jar rewritten".equals(event.getMessage()))
            .singleElement()
            .satisfies(event -> {
              assertThat(event.getLevel()).isEqualTo(Level.ERROR);
              assertThat(event.getKeyValuePairs())
                  .extracting(pair -> pair.key + "=" + pair.value)
                  .contains("effect=class loading corrupt");
            });
      }
      verify(notifications)
          .send(
              argThat(sent ->
                  sent.topic() == Notification.Topic.INSTALL
                      && sent.title().contains("restart")
                      && sent.body().contains("the running jar was rebuilt")));
    }

    @Test
    void reportsTheResolvedStagedTargetRemovedAsCorrupt(@TempDir Path dir) throws Exception {
      Path staged = Files.writeString(dir.resolve("jagt-run-20260819-120000.jar"), "one build");
      Path link = Files.createSymbolicLink(dir.resolve("jagt-run.jar"), staged);
      when(host.jar()).thenReturn(Optional.of(link));
      RunningJarWatch watch = new RunningJarWatch(notifications, host, supervisor, stamps);

      Files.delete(staged);
      try (FakeLogCapture log = new FakeLogCapture(RunningJarWatch.class)) {
        watch.run();

        assertThat(log.events())
            .filteredOn(logged -> "running jar rewritten".equals(logged.getMessage()))
            .singleElement()
            .satisfies(logged -> assertThat(logged.getLevel()).isEqualTo(Level.ERROR));
      }
      verify(notifications)
          .send(
              argThat(sent ->
                  sent.topic() == Notification.Topic.INSTALL && sent.title().contains("restart")));
    }
  }

  @Nested
  class RewriteAdvice {
    @Test
    void namesTheRestartVerbWhenSupervisorStands(@TempDir Path dir) throws Exception {
      Path jar = Files.writeString(dir.resolve("jagt.jar"), "first build");
      when(host.jar()).thenReturn(Optional.of(jar));
      when(supervisor.present()).thenReturn(true);
      RunningJarWatch watch = new RunningJarWatch(notifications, host, supervisor, stamps);

      Files.writeString(jar, "a different build entirely");
      Files.setLastModifiedTime(jar, FileTime.fromMillis(1_700_000_000_000L));
      watch.run();

      verify(notifications).send(argThat(sent -> sent.body().contains("press `restart`")));
    }

    @Test
    void knowsItIsRunningTheJarTheBuildRewrites(@TempDir Path dir) throws IOException {
      Path built =
          Files.writeString(
              Files.createDirectories(dir.resolve("build/libs")).resolve("jagt.jar"), "x");

      when(host.jar()).thenReturn(Optional.of(built));

      assertThat(
              new RunningJarWatch(notifications, host, supervisor, stamps).runningTheBuildsOwnJar())
          .isTrue();
    }

    @Test
    void rewriteAdviceForInstalledJarNamesNoSourceBuild(@TempDir Path dir) throws IOException {
      Path installed =
          Files.writeString(
              Files.createDirectories(dir.resolve("versions/0.24.1")).resolve("jagt.jar"), "x");
      when(host.jar()).thenReturn(Optional.of(installed));

      assertThat(new RunningJarWatch(notifications, host, supervisor, stamps).rewriteFix())
          .doesNotContain("gradlew");
    }

    @Test
    void saysNothingAboutAnInstalledReleaseJar(@TempDir Path dir) throws IOException {
      Path installed =
          Files.writeString(
              Files.createDirectories(dir.resolve("versions/0.24.1")).resolve("jagt.jar"), "x");

      when(host.jar()).thenReturn(Optional.of(installed));

      assertThat(
              new RunningJarWatch(notifications, host, supervisor, stamps).runningTheBuildsOwnJar())
          .isFalse();
    }
  }

  @Nested
  class WatchScope {
    @Test
    void watchesNothingWhenTheProcessDidNotStartFromJar() {
      RunningJarWatch watch = new RunningJarWatch(notifications, host, supervisor, stamps);

      watch.run();

      verifyNoInteractions(notifications);
    }

    @Test
    void saysNothingAboutStagedCopyTheBuildNeverTouches(@TempDir Path dir) throws IOException {
      Path staged = Files.writeString(dir.resolve("jagt-run-20260819-120000.jar"), "x");

      when(host.jar()).thenReturn(Optional.of(staged));

      assertThat(
              new RunningJarWatch(notifications, host, supervisor, stamps).runningTheBuildsOwnJar())
          .isFalse();
    }
  }
}
