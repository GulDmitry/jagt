package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.port.host.Processes;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Git reads that never hold a vast change in memory: cut at a bound, or digested as they stream.
 */
@Component
@RequiredArgsConstructor
public class BoundedGit {

  private final Processes processRunner;

  Processes.Result run(Path workingDir, int maxStdoutChars, List<String> command) {
    return processRunner.runBounded(workingDir, GitCommands.GIT_TIMEOUT, maxStdoutChars, command);
  }

  /**
   * The SHA-256 of the command's whole stdout, read as it streams; a read past the timeout is
   * killed.
   */
  String digest(Path workingDir, List<String> command) {
    Process process = processRunner.start(workingDir, command);
    CompletableFuture<Process> _ =
        process
            .onExit()
            .orTimeout(GitCommands.GIT_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS)
            .exceptionally(_ -> {
              process.destroyForcibly();
              return process;
            });
    try (InputStream out = process.getInputStream()) {
      MessageDigest sha = MessageDigest.getInstance("SHA-256");
      new DigestInputStream(out, sha).transferTo(OutputStream.nullOutputStream());
      if (!process.waitFor(1, TimeUnit.SECONDS) || process.exitValue() != 0) {
        throw new Processes.CommandFailed("git digest failed: " + String.join(" ", command));
      }
      return HexFormat.of().formatHex(sha.digest());
    } catch (IOException | NoSuchAlgorithmException e) {
      throw new Processes.CommandFailed("git digest failed: " + String.join(" ", command), e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new Processes.CommandFailed("git digest interrupted: " + String.join(" ", command), e);
    } finally {
      process.destroyForcibly();
    }
  }
}
