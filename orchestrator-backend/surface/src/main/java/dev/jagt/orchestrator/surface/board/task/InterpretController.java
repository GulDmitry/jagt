package dev.jagt.orchestrator.surface.board.task;

import dev.jagt.orchestrator.surface.board.task.TaskCommandsController.ActionResult;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class InterpretController {

  private final NaturalLanguageDispatch naturalLanguage;

  /** The model only proposes; the proposal passes the same gate as a button. */
  @PostMapping("/interpret")
  public ActionResult interpret(@RequestBody InterpretRequest request) {
    return ActionResult.global(naturalLanguage.interpret(request.text()));
  }

  public record InterpretRequest(String text) {}
}
