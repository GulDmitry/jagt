package dev.jagt.orchestrator.task.session;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.fasterxml.jackson.annotation.Nulls;
import dev.jagt.orchestrator.task.usage.ModelTier;
import lombok.With;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * What a task's session has signed: times in millis, 0 meaning never (a file holding the old ask
 * flag reads as not asked); {@code halt} null while nothing has stopped it.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Session(
    @With long movedAt,
    @With long workStartedAt,
    @With long reportedAt,
    @With @Nullable Halt halt,
    @With long quietSince,
    @With @Nullable String log,
    @With
        @JsonAlias("stampedAsk")
        @JsonDeserialize(using = AskStampReader.class)
        @JsonSetter(nulls = Nulls.AS_EMPTY)
        long askedAt,
    @With @JsonUnwrapped Start start) {

  public static Session defaults() {
    return new Session(0, 0, 0, null, 0, null, 0, new Start(0, null, null, null, null, 0, 0, null));
  }

  public boolean hasStampedAsk() {
    return askedAt > 0;
  }

  public int generation() {
    return start.generation();
  }

  public @Nullable Window window() {
    return start.window();
  }

  /** The command the agent ran as the last read found it; null while it ran none. */
  public @Nullable Command command() {
    return start.command();
  }

  public Session withCommand(@Nullable Command command) {
    return withStart(start.withCommand(command));
  }

  public Session withGeneration(int generation) {
    return withStart(start.withGeneration(generation));
  }

  public Session withWindow(@Nullable Window window) {
    return withStart(start.withWindow(window));
  }

  public @Nullable ModelTier tier() {
    return start.tier();
  }

  public Session withTier(@Nullable ModelTier tier) {
    return withStart(start.withTier(tier));
  }

  /** The CLI the session runs in; null where none was recorded, which is the running CLI. */
  public @Nullable String cli() {
    return start.cli();
  }

  public Session withCli(@Nullable String cli) {
    return withStart(start.withCli(cli));
  }

  /** The rung the session started on; null where none was recorded. */
  public @Nullable StartRung rung() {
    return start.rung();
  }

  public Session withRung(@Nullable StartRung rung) {
    return withStart(start.withRung(rung));
  }

  /** Sessions started fresh for the context limit, and when the last one started. */
  public int freshStarts() {
    return start.freshStarts();
  }

  public long freshStartAt() {
    return start.freshStartAt();
  }

  public Session withFreshStarts(int count, long at) {
    return withStart(start.withFreshStarts(count).withFreshStartAt(at));
  }

  /**
   * The record of a session just started: no read has seen it, and its start is stamped by the
   * first one; {@code generation} counts the starts.
   */
  public static Session startedOver(Session previous) {
    return defaults()
        .withGeneration(previous.generation() + 1)
        .withFreshStarts(previous.freshStarts(), previous.freshStartAt())
        .withWindow(new Window(Window.State.UNREAD, 0, 0));
  }

  /**
   * A session started over and not yet read takes {@code now} as its start; any other is as it was.
   */
  public Session readAt(long now) {
    return awaitingFirstRead() ? withMovedAt(now).withWindow(null) : this;
  }

  /** Started over and not yet read. */
  public boolean awaitingFirstRead() {
    Window window = window();
    return window != null && window.state() == Window.State.UNREAD && window.at() == 0;
  }

  /**
   * The record a file holds, a silence an older file stamped on the task standing as the quiet it
   * was.
   */
  public static Session migrated(@Nullable Session stored, @Nullable Long legacySilentSince) {
    Session session = stored == null ? defaults() : stored;
    boolean unmarked = session.halt() == null && session.quietSince() == 0;
    return unmarked && legacySilentSince != null && legacySilentSince > 0
        ? session.withQuietSince(legacySilentSince)
        : session;
  }

  /** Whether its process runs as the last window read showed; null where no read has told. */
  public @Nullable Boolean alive() {
    Window window = window();
    if (window == null || window.state() == Window.State.UNREAD) {
      return null;
    }
    return window.state() == Window.State.RUNNING;
  }

  /**
   * When it last signed life, stopped or was last seen by a read, the latest of the three; 0 where
   * it has signed nothing.
   */
  public long idleSince() {
    return Math.max(Math.max(movedAt, quietSince), halt == null ? 0 : halt.at());
  }

  /** The quiet ended and a failed or gone halt cleared; an idle halt stays. */
  public Session calmed() {
    return withQuietSince(0).withHalt(halt != null && halt.kind() == Halt.Kind.IDLE ? halt : null);
  }

  /**
   * Which start of the session this is, what the last read of its window made of it, the model tier
   * it runs on, the CLI it runs in and the command it was running.
   */
  @JsonIgnoreProperties(ignoreUnknown = true)
  @JsonInclude(JsonInclude.Include.NON_NULL)
  @With
  public record Start(
      int generation,
      @Nullable Window window,
      @Nullable ModelTier tier,
      @Nullable String cli,
      @Nullable StartRung rung,
      @JsonInclude(JsonInclude.Include.NON_DEFAULT) @JsonSetter(nulls = Nulls.AS_EMPTY)
          int freshStarts,
      @JsonInclude(JsonInclude.Include.NON_DEFAULT) @JsonSetter(nulls = Nulls.AS_EMPTY)
          long freshStartAt,
      @Nullable Command command) {}

  /** A tool in flight: the executable only, never its arguments, and its start in epoch millis. */
  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Command(String executable, long startedAt) {}

  /** The index of the rung in {@code agent.tiers}, and the model that rung ran. */
  @JsonIgnoreProperties(ignoreUnknown = true)
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record StartRung(int index, String model) {}

  /** How a session stopped, when, and why in the words a human reads. */
  @JsonIgnoreProperties(ignoreUnknown = true)
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record Halt(Kind kind, long at, @Nullable String cause) {

    public enum Kind {
      IDLE,
      FAILED,
      GONE
    }
  }

  /** What the session's terminal window showed when last read, and when it last printed. */
  @JsonIgnoreProperties(ignoreUnknown = true)
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record Window(State state, long at, long printedAt) {

    public enum State {
      MISSING,
      DEAD_SHELL,
      RUNNING,
      UNREAD
    }
  }
}
