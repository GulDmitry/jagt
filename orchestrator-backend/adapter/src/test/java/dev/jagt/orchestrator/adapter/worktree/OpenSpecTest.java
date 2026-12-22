package dev.jagt.orchestrator.adapter.worktree;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.Processes;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentMatcher;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;

class OpenSpecTest {

  private static final List<String> VALIDATE =
      List.of(
          "/bin/openspec",
          "validate",
          "abc-42",
          "--type",
          "change",
          "--strict",
          "--no-interactive",
          "--json");

  private static final List<String> ARCHIVE =
      List.of("/bin/openspec", "archive", "abc-42", "-y", "--json");

  private static final ArgumentMatcher<List<String>> NOT_VERSION =
      command -> !command.contains("--version");

  private static final List<String> VERSION = List.of("/bin/openspec", "--version");

  private static final Processes.Result CURRENT = new Processes.Result(0, "2.4.2\n", "");

  private static final Processes.Result VALID =
      new Processes.Result(0, "{\"items\":[{\"valid\":true,\"issues\":[]}]}", "");

  private static final Processes.Result INVALID =
      new Processes.Result(
          1,
          """
          {"items":[{"valid":false,"issues":[{"level":"ERROR","path":"file","message":"Change must have at least one delta"}]}]}
          """,
          "");

  private final HostMachine host = mock(HostMachine.class);
  private final Processes processes = mock(Processes.class, new CurrentVersion());

  @Nested
  class ChangeLookup {
    @Test
    void asksForChangeWhereTheTaskOpenedNone(@TempDir Path worktree) throws IOException {
      Files.createDirectories(worktree.resolve("openspec/changes/archive"));
      OpenSpec specs = new OpenSpec(new OpenSpecCli(mock(Processes.class), host));

      assertThat(specs.owed(worktree, null, "ABC-42"))
          .get()
          .asString()
          .contains("openspec new change abc-42", "openspec instructions specs --change abc-42");
    }

    @Test
    void namesSkipSpecsBeforeTheInstructionsAndTheInstructionsOnce(@TempDir Path worktree)
        throws IOException {
      Files.createDirectories(worktree.resolve("openspec/changes"));
      OpenSpec specs = new OpenSpec(new OpenSpecCli(mock(Processes.class), host));

      String refusal = specs.owed(worktree, null, "ABC-42").orElseThrow();

      assertThat(refusal).containsOnlyOnce("openspec instructions");
      assertThat(refusal.indexOf("skip_specs: true"))
          .isNotNegative()
          .isLessThan(refusal.indexOf("openspec instructions"));
    }

    @Test
    void asksForChangeWhenOnlyAnotherTasksChangeIsOpen(@TempDir Path worktree) throws IOException {
      Files.createDirectories(worktree.resolve("openspec/changes/xyz-7"));
      OpenSpec specs = new OpenSpec(new OpenSpecCli(mock(Processes.class), host));

      assertThat(specs.owed(worktree, null, "ABC-42"))
          .get()
          .asString()
          .contains("openspec new change abc-42");
    }

    @Test
    void asksForChangeWhenOnlyAnotherTasksChangeWasArchived(@TempDir Path worktree)
        throws IOException {
      Files.createDirectories(worktree.resolve("openspec/changes/archive/2026-10-06-xyz-7"));
      OpenSpec specs = new OpenSpec(new OpenSpecCli(mock(Processes.class), host));

      assertThat(specs.owed(worktree, null, "ABC-42"))
          .get()
          .asString()
          .contains("openspec new change abc-42");
    }

    @Test
    void asksForChangeWhenTheOnlyEntryNamedAfterTheTaskIsFile(@TempDir Path worktree)
        throws IOException {
      Files.createDirectories(worktree.resolve("openspec/changes"));
      Files.writeString(worktree.resolve("openspec/changes/abc-42"), "notes");
      OpenSpec specs = new OpenSpec(new OpenSpecCli(mock(Processes.class), host));

      assertThat(specs.owed(worktree, null, "ABC-42"))
          .get()
          .asString()
          .contains("openspec new change abc-42");
    }

    @Test
    void validatesLaterRoundsChangeOpenedUnderTheTasksNameWithSuffix(@TempDir Path worktree)
        throws IOException {
      when(host.resolve("openspec")).thenReturn("/bin/openspec");
      TestOpenSpecChangeBuilder.change(worktree.resolve("openspec/changes/abc-42-2")).build();
      when(processes.run(eq(worktree), any(Duration.class), anyMap(), argThat(NOT_VERSION)))
          .thenReturn(INVALID);

      assertThat(new OpenSpec(new OpenSpecCli(processes, host)).owed(worktree, null, "ABC-42"))
          .get()
          .asString()
          .contains("openspec/changes/abc-42-2 does not validate");
    }

    @Test
    void validatesChangeNamedAfterTheKeyInUpperCaseUnderTheNamedSpecRoot(@TempDir Path worktree)
        throws IOException {
      when(host.resolve("openspec")).thenReturn("/bin/openspec");
      TestOpenSpecChangeBuilder.change(worktree.resolve("specs/openspec/changes/ABC-42-login"))
          .build();
      when(processes.run(
              eq(worktree.resolve("specs")),
              any(Duration.class),
              anyMap(),
              eq(
                  List.of(
                      "/bin/openspec",
                      "validate",
                      "ABC-42-login",
                      "--type",
                      "change",
                      "--strict",
                      "--no-interactive",
                      "--json"))))
          .thenReturn(INVALID);

      when(processes.run(eq(worktree.resolve("specs")), any(Duration.class), anyMap(), eq(VERSION)))
          .thenReturn(CURRENT);
      assertThat(
              new OpenSpec(new OpenSpecCli(processes, host))
                  .owed(worktree, "specs/openspec", "ABC-42"))
          .get()
          .asString()
          .contains("specs/openspec/changes/ABC-42-login does not validate");
    }

    @Test
    void owesNothingOnceTheChangeArchivedUnderTheKeyInUpperCase(@TempDir Path worktree)
        throws IOException {
      Files.createDirectories(
          worktree.resolve("specs/openspec/changes/archive/2026-10-06-ABC-42-login"));
      OpenSpec specs = new OpenSpec(new OpenSpecCli(mock(Processes.class), host));

      assertThat(specs.owed(worktree, "specs/openspec", "ABC-42")).isEmpty();
    }
  }

  @Nested
  class HandBackValidation {
    @Test
    void owesNothingOnceAnEarlierRoundArchivedTheChange(@TempDir Path worktree) throws IOException {
      Files.createDirectories(worktree.resolve("openspec/changes/archive/2026-10-06-abc-42"));
      OpenSpec specs = new OpenSpec(new OpenSpecCli(mock(Processes.class), host));

      assertThat(specs.owed(worktree, null, "ABC-42")).isEmpty();
    }

    @Test
    void relaysWhatTheValidatorSaidAboutAnInvalidChange(@TempDir Path worktree) throws IOException {
      when(host.resolve("openspec")).thenReturn("/bin/openspec");
      TestOpenSpecChangeBuilder.change(worktree.resolve("openspec/changes/abc-42")).build();
      when(processes.run(eq(worktree), any(Duration.class), anyMap(), eq(VALIDATE)))
          .thenReturn(INVALID);

      assertThat(new OpenSpec(new OpenSpecCli(processes, host)).owed(worktree, null, "ABC-42"))
          .get()
          .asString()
          .contains("Change must have at least one delta");
    }

    @Test
    void refusesHandBackWhoseDeltaArchiveWouldRefuse(@TempDir Path worktree) throws IOException {
      when(host.resolve("openspec")).thenReturn("/bin/openspec");
      TestOpenSpecChangeBuilder.change(worktree.resolve("openspec/changes/abc-42")).build();
      when(processes.run(eq(worktree), any(Duration.class), anyMap(), eq(VALIDATE)))
          .thenReturn(
              new Processes.Result(
                  0,
                  """
                  {"items":[{"valid":true,"issues":[{"level":"INFO","path":"board/spec.md",
                  "message":"Archive would refuse this delta: board MODIFIED failed - not found"}]}]}
                  """,
                  ""));

      assertThat(new OpenSpec(new OpenSpecCli(processes, host)).owed(worktree, null, "ABC-42"))
          .get()
          .asString()
          .contains("INFO board/spec.md: Archive would refuse this delta");
    }

    @Test
    void refusesToFoldChangeThatDoesNotValidate(@TempDir Path worktree) throws IOException {
      when(host.resolve("openspec")).thenReturn("/bin/openspec");
      TestOpenSpecChangeBuilder.change(worktree.resolve("openspec/changes/abc-42")).build();
      when(processes.run(eq(worktree), any(Duration.class), anyMap(), eq(VALIDATE)))
          .thenReturn(INVALID);

      assertThatThrownBy(
              () -> new OpenSpec(new OpenSpecCli(processes, host)).fold(worktree, null, "ABC-42"))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("Change must have at least one delta");
      verify(processes, never()).run(any(), any(), anyMap(), eq(ARCHIVE));
    }

    @Test
    void foldsValidChangeWithTelemetryOff(@TempDir Path worktree) throws IOException {
      TestOpenSpecChangeBuilder.change(worktree.resolve("openspec/changes/abc-42")).build();
      when(processes.run(eq(worktree), any(Duration.class), anyMap(), argThat(NOT_VERSION)))
          .thenReturn(VALID);
      when(host.resolve("openspec")).thenReturn("/bin/openspec");

      new OpenSpec(new OpenSpecCli(processes, host)).fold(worktree, null, "ABC-42");

      verify(processes)
          .run(
              eq(worktree),
              any(Duration.class),
              argThat(env -> "0".equals(env.get("OPENSPEC_TELEMETRY"))),
              eq(ARCHIVE));
    }

    @Test
    void refusesHandBackOfChangeThatHoldsNoProposal(@TempDir Path worktree) throws IOException {
      when(host.resolve("openspec")).thenReturn("/bin/openspec");
      Files.createDirectories(worktree.resolve("openspec/changes/abc-42"));

      assertThat(new OpenSpec(new OpenSpecCli(processes, host)).owed(worktree, null, "ABC-42"))
          .get()
          .asString()
          .contains("openspec/changes/abc-42 holds no proposal.md");
      verify(processes, never()).run(any(), any(), anyMap(), eq(VALIDATE));
    }

    @Test
    void refusesToFoldChangeThatHoldsNoProposal(@TempDir Path worktree) throws IOException {
      when(host.resolve("openspec")).thenReturn("/bin/openspec");
      Files.createDirectories(worktree.resolve("openspec/changes/abc-42"));

      assertThatThrownBy(
              () -> new OpenSpec(new OpenSpecCli(processes, host)).fold(worktree, null, "ABC-42"))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("holds no proposal.md");
    }

    @Test
    void refusesToFoldChangeWhoseArchiveRefusesWithItsCodeAndFix(@TempDir Path worktree)
        throws IOException {
      TestOpenSpecChangeBuilder.change(worktree.resolve("openspec/changes/abc-42")).build();
      when(host.resolve("openspec")).thenReturn("/bin/openspec");
      when(processes.run(eq(worktree), any(Duration.class), anyMap(), eq(VALIDATE)))
          .thenReturn(VALID);
      when(processes.run(eq(worktree), any(Duration.class), anyMap(), eq(ARCHIVE)))
          .thenReturn(
              new Processes.Result(
                  1,
                  """
                  {"archive":null,"status":[{"severity":"error","code":"archive_spec_update_failed",
                  "message":"board MODIFIED failed - not found","fix":"Fix the change delta specs"}]}
                  """,
                  ""));

      assertThatThrownBy(
              () -> new OpenSpec(new OpenSpecCli(processes, host)).fold(worktree, null, "ABC-42"))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining(
              "archive_spec_update_failed: board MODIFIED failed - not found",
              "fix: Fix the change delta specs");
    }
  }

  @Nested
  class ValidatorOutput {
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock =
            """
            '' | unknown option
            {"items":[{"valid":false,"issues":[]}]} | crashed
            """)
    void refusesWithTheRawOutputWhereTheValidatorNamesNoIssue(
        String stdout, String stderr, @TempDir Path worktree) throws IOException {
      when(host.resolve("openspec")).thenReturn("/bin/openspec");
      TestOpenSpecChangeBuilder.change(worktree.resolve("openspec/changes/abc-42")).build();
      when(processes.run(eq(worktree), any(Duration.class), anyMap(), eq(VALIDATE)))
          .thenReturn(new Processes.Result(1, stdout, stderr));

      assertThat(new OpenSpec(new OpenSpecCli(processes, host)).owed(worktree, null, "ABC-42"))
          .get()
          .asString()
          .contains(stderr);
    }
  }

  @Nested
  class CliVersion {
    @Test
    void refusesHandBackWhereTheCliIsOlderThanTheMinimum(@TempDir Path worktree)
        throws IOException {
      when(host.resolve("openspec")).thenReturn("/bin/openspec");
      TestOpenSpecChangeBuilder.change(worktree.resolve("openspec/changes/abc-42")).build();
      when(processes.run(eq(worktree), any(Duration.class), anyMap(), eq(VERSION)))
          .thenReturn(new Processes.Result(0, "2.4.1\n", ""));
      OpenSpec specs = new OpenSpec(new OpenSpecCli(processes, host));

      assertThatThrownBy(() -> specs.owed(worktree, null, "ABC-42"))
          .isInstanceOf(PortFailure.class)
          .hasMessageContaining("npm i -g @fission-ai/openspec@2.4.2");
      verify(processes, never()).run(any(), any(), anyMap(), eq(VALIDATE));
    }

    @Test
    void refusesFoldWhereTheCliIsOlderThanTheMinimum(@TempDir Path worktree) throws IOException {
      when(host.resolve("openspec")).thenReturn("/bin/openspec");
      TestOpenSpecChangeBuilder.change(worktree.resolve("openspec/changes/abc-42")).build();
      when(processes.run(any(), any(), any(), eq(VERSION)))
          .thenReturn(new Processes.Result(0, "2.4.1\n", ""));

      assertThatThrownBy(
              () -> new OpenSpec(new OpenSpecCli(processes, host)).fold(worktree, null, "ABC-42"))
          .isInstanceOf(PortFailure.class)
          .hasMessageContaining("npm i -g @fission-ai/openspec@2.4.2");
      verify(processes, never()).run(any(), any(), anyMap(), eq(ARCHIVE));
    }
  }

  @Nested
  class ArchiveTrial {
    @Test
    void refusesHandBackWhoseChangeRemovesTheLastRequirementWithoutRetiringAndTriesItOnCopy(
        @TempDir Path worktree) throws IOException {
      when(host.resolve("openspec")).thenReturn("/bin/openspec");
      TestOpenSpecChangeBuilder.change(worktree.resolve("openspec/changes/abc-42")).build();
      when(processes.run(eq(worktree), any(Duration.class), anyMap(), eq(VALIDATE)))
          .thenReturn(VALID);
      when(processes.run(
              argThat((Path directory) -> !worktree.equals(directory)),
              any(Duration.class),
              anyMap(),
              eq(ARCHIVE)))
          .thenReturn(
              new Processes.Result(
                  1,
                  """
                  {"archive":null,"status":[{"severity":"error","code":"archive_spec_validation_failed",
                  "message":"Rebuilt spec for 'board' failed validation.",
                  "fix":"add `retire_capabilities: true` to the change's .openspec.yaml"}]}
                  """,
                  ""));

      assertThat(new OpenSpec(new OpenSpecCli(processes, host)).owed(worktree, null, "ABC-42"))
          .get()
          .asString()
          .contains(
              "openspec/changes/abc-42 cannot be archived",
              "archive_spec_validation_failed: Rebuilt spec for 'board' failed validation.",
              "fix: add `retire_capabilities: true`");
      verify(processes, never()).run(eq(worktree), any(), anyMap(), eq(ARCHIVE));
      assertThat(worktree.resolve("openspec/changes/abc-42")).isDirectory();
    }

    @Test
    void doesNotTryTheArchiveOfChangeTheValidatorRefused(@TempDir Path worktree)
        throws IOException {
      when(host.resolve("openspec")).thenReturn("/bin/openspec");
      TestOpenSpecChangeBuilder.change(worktree.resolve("openspec/changes/abc-42")).build();
      when(processes.run(eq(worktree), any(Duration.class), anyMap(), eq(VALIDATE)))
          .thenReturn(INVALID);

      new OpenSpec(new OpenSpecCli(processes, host)).owed(worktree, null, "ABC-42");

      verify(processes, never()).run(any(), any(), anyMap(), eq(ARCHIVE));
    }
  }

  @Nested
  class NodeAndCliPath {
    @Test
    void findsNodeBesideTheCliWhenJagtsPathLacksIt(@TempDir Path worktree) throws IOException {
      when(host.resolve("openspec")).thenReturn("/opt/homebrew/bin/openspec");
      TestOpenSpecChangeBuilder.change(worktree.resolve("openspec/changes/abc-42")).build();
      when(processes.run(eq(worktree), any(Duration.class), anyMap(), argThat(NOT_VERSION)))
          .thenReturn(VALID);

      new OpenSpec(new OpenSpecCli(processes, host)).fold(worktree, null, "ABC-42");

      verify(processes)
          .run(
              eq(worktree),
              any(Duration.class),
              argThat(env -> String.valueOf(env.get("PATH")).startsWith("/opt/homebrew/bin")),
              eq(List.of("/opt/homebrew/bin/openspec", "archive", "abc-42", "-y", "--json")));
    }

    @Test
    void keepsJagtsOwnPathAfterTheClisDirectory(@TempDir Path worktree) throws IOException {
      when(host.env("PATH")).thenReturn(Optional.of("/usr/bin"));
      when(host.resolve("openspec")).thenReturn("/opt/homebrew/bin/openspec");
      TestOpenSpecChangeBuilder.change(worktree.resolve("openspec/changes/abc-42")).build();
      when(processes.run(eq(worktree), any(Duration.class), anyMap(), argThat(NOT_VERSION)))
          .thenReturn(VALID);

      when(processes.run(
              argThat((Path directory) -> !worktree.equals(directory)),
              any(Duration.class),
              anyMap(),
              any()))
          .thenReturn(new Processes.Result(0, "", ""));
      new OpenSpec(new OpenSpecCli(processes, host)).owed(worktree, null, "ABC-42");

      verify(processes, atLeastOnce())
          .run(
              eq(worktree),
              any(Duration.class),
              argThat(env -> "/opt/homebrew/bin:/usr/bin".equals(env.get("PATH"))),
              any());
    }
  }

  @Nested
  class SpecRootReads {
    @Test
    void owesNothingWhereTheRepositoryKeepsNoSpecs(@TempDir Path worktree) {
      OpenSpec specs = new OpenSpec(new OpenSpecCli(mock(Processes.class), host));

      assertThat(specs.owed(worktree, null, "ABC-42")).isEmpty();
    }

    @Test
    void refusesSpecRootTheCliCannotRead(@TempDir Path worktree) throws IOException {
      Files.createDirectories(worktree.resolve("specs/changes"));
      OpenSpec specs = new OpenSpec(new OpenSpecCli(mock(Processes.class), host));

      assertThat(specs.owed(worktree, "specs", "ABC-42"))
          .get()
          .asString()
          .contains("specs is not a folder named openspec");
    }

    @Test
    void saysItCouldNotReadTheChangesDirectoryWhereItsPermissionsRefuseTheListing(
        @TempDir Path worktree) throws IOException {
      Path changes = Files.createDirectories(worktree.resolve("openspec/changes"));
      OpenSpec specs = new OpenSpec(new OpenSpecCli(mock(Processes.class), host));
      Files.setPosixFilePermissions(changes, java.util.Set.of());
      try {
        assertThat(specs.owed(worktree, null, "ABC-42"))
            .get()
            .asString()
            .startsWith("could not read openspec/changes");
      } finally {
        Files.setPosixFilePermissions(
            changes, java.nio.file.attribute.PosixFilePermissions.fromString("rwx------"));
      }
    }
  }

  private static final class CurrentVersion implements Answer<Object> {
    @Override
    public @Nullable Object answer(InvocationOnMock call) {
      Object[] arguments = call.getArguments();
      return arguments.length > 0
              && arguments[arguments.length - 1] instanceof List<?> command
              && command.contains("--version")
          ? CURRENT
          : null;
    }
  }
}
