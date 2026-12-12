package dev.jagt.orchestrator.service.project;

import com.fasterxml.jackson.annotation.JsonProperty;
import dev.jagt.orchestrator.port.PortFailure;
import java.nio.file.Path;
import org.jspecify.annotations.Nullable;

/** A change to the configuration file that did not land; the file holds its last good content. */
public final class ConfigWriteFailed extends PortFailure {

  private static final long serialVersionUID = 1L;

  private final Reason reason;
  private final transient Path file;

  public ConfigWriteFailed(Reason reason, Path file, String detail, @Nullable Throwable cause) {
    super(sentence(reason, file, detail), cause);
    this.reason = reason;
    this.file = file;
  }

  public Reason reason() {
    return reason;
  }

  public Path file() {
    return file;
  }

  private static String sentence(Reason reason, Path file, String detail) {
    String name = String.valueOf(file.getFileName());
    return switch (reason) {
      case NOT_WRITABLE -> "Cannot change " + file + ": it is not writable here";
      case WRITE_FAILED -> "Cannot change " + file + ": " + detail;
      case RESTORED -> name + " did not read after the change, so it was put back: " + detail;
      case NOT_RESTORED ->
          name
              + " did not read after the change and the last good file was not put back: "
              + detail;
    };
  }

  public enum Reason {
    NOT_WRITABLE("NOT_WRITABLE"),
    WRITE_FAILED("WRITE_FAILED"),
    @JsonProperty("UNREADABLE_RESTORED")
    RESTORED("UNREADABLE_RESTORED"),
    @JsonProperty("UNREADABLE_NOT_RESTORED")
    NOT_RESTORED("UNREADABLE_NOT_RESTORED");

    private final String wire;

    Reason(String wire) {
      this.wire = wire;
    }

    public String wire() {
      return wire;
    }
  }
}
