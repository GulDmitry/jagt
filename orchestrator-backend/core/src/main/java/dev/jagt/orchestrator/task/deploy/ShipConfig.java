package dev.jagt.orchestrator.task.deploy;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.jspecify.annotations.Nullable;

/**
 * {@code by}: {@code session} (default) leaves the push and the request to the session, {@code
 * jagt} makes jagt push the task's branch and open the request. {@code template}: a file of the
 * repository holding the request's description; none = the title alone.
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ShipConfig(@Nullable String by, @Nullable String template) {

  public static final String JAGT = "jagt";
}
