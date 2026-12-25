package dev.jagt.orchestrator.guard;

import dev.jagt.orchestrator.guard.check.CommandCheck.Verdict;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

/**
 * One guard call: {@code <state-directory> <guard> [argument...]}, the call's text on stdin. Exit 2
 * blocks with the reason on stderr; exit 0 passes; exit 1 reports a guard that could not run, which
 * the session is not stopped by: one {@code guard failed} line names the guard and the cause.
 */
public final class GuardCall {

  private static final int BLOCK = 2;
  private static final int FAILED = 1;
  private static final int ARGUMENTS = 2;

  private final Path workingDirectory;
  private final InputStream stdin;
  private final PrintStream stderr;

  public GuardCall(Path workingDirectory, InputStream stdin, PrintStream stderr) {
    this.workingDirectory = workingDirectory;
    this.stdin = stdin;
    this.stderr = stderr;
  }

  public int run(String... args) {
    if (args.length < ARGUMENTS) {
      return failed("none", "no guard named");
    }
    Path state = Path.of(args[0]);
    String name = args[1];
    List<String> arguments = Arrays.asList(args).subList(ARGUMENTS, args.length);
    try {
      String input = new String(stdin.readAllBytes(), StandardCharsets.UTF_8);
      Guards guards = new Guards(workingDirectory, state);
      return guards
          .named(name, arguments)
          .map(guard -> exit(guard.judge(input)))
          .orElseGet(() -> failed(name, "no such guard"));
    } catch (IOException e) {
      failed(name, "stdin unreadable: " + e.getMessage());
      throw new UncheckedIOException("guard failed: " + name, e);
    }
  }

  private int exit(Verdict verdict) {
    if (verdict instanceof Verdict.Refused refused) {
      stderr.println(refused.reason());
      return BLOCK;
    }
    return 0;
  }

  private int failed(String name, String cause) {
    stderr.println("guard failed rule=" + name + " cause=" + cause);
    return FAILED;
  }
}
