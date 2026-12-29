package dev.jagt.orchestrator.surface.board.filter;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.project.ConfigWriteFailed;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.util.DisconnectedClientHelper;

@RestControllerAdvice
@Slf4j
public class RefusedRequests {

  @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
  public ResponseEntity<Map<String, String>> refused(RuntimeException e) {
    String message = e.getMessage() == null ? "refused" : e.getMessage();
    return ResponseEntity.badRequest()
        .body(
            e instanceof Refusal refusal
                ? Map.of("error", message, "code", refusal.code().wire())
                : Map.of("error", message));
  }

  @ExceptionHandler(ConfigWriteFailed.class)
  public ResponseEntity<Map<String, String>> notWritten(ConfigWriteFailed e) {
    HttpStatus status =
        e.reason() == ConfigWriteFailed.Reason.NOT_WRITABLE
            ? HttpStatus.CONFLICT
            : HttpStatus.INTERNAL_SERVER_ERROR;
    return ResponseEntity.status(status)
        .body(Map.of("error", String.valueOf(e.getMessage()), "code", e.reason().wire()));
  }

  /** A request the framework could not bind answers in the same shape as a refusal. */
  @ExceptionHandler({
    ServletRequestBindingException.class,
    HttpMessageNotReadableException.class,
    HttpRequestMethodNotSupportedException.class,
    HttpMediaTypeNotSupportedException.class,
    MethodArgumentTypeMismatchException.class
  })
  public ResponseEntity<Map<String, String>> malformed(Exception e, HttpServletRequest request) {
    log.atWarn()
        .setMessage("request refused")
        .addKeyValue("url", request.getRequestURI())
        .addKeyValue("cause", Causes.of(e))
        .log();
    String said =
        e instanceof HttpMessageNotReadableException
            ? "the request body is not readable JSON"
            : e.getMessage();
    return ResponseEntity.status(
            e instanceof ErrorResponse framework
                ? framework.getStatusCode()
                : HttpStatus.BAD_REQUEST)
        .body(Map.of("error", said));
  }

  @ExceptionHandler(AsyncRequestNotUsableException.class)
  public void clientGone() {
    // the browser closed the stream; nobody is left to answer
  }

  @ExceptionHandler(Processes.Stopped.class)
  public ResponseEntity<Map<String, String>> cutByStop(HttpServletRequest request) {
    log.atInfo()
        .setMessage("request cut by stop")
        .addKeyValue("url", request.getRequestURI())
        .log();
    return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
        .body(Map.of("error", "jagt is stopping"));
  }

  @ExceptionHandler(Exception.class)
  public @Nullable ResponseEntity<Map<String, String>> failed(
      Exception e, HttpServletRequest request) {
    if (DisconnectedClientHelper.isClientDisconnectedException(e)) {
      return null;
    }
    if (e instanceof ErrorResponse framework) {
      return ResponseEntity.status(framework.getStatusCode())
          .body(Map.of("error", String.valueOf(e.getMessage())));
    }
    log.atError()
        .setMessage("request failed")
        .addKeyValue("url", request.getRequestURI())
        .addKeyValue("cause", Causes.of(e))
        .setCause(e)
        .log();
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
        .body(Map.of("error", "the board could not answer the request"));
  }
}
