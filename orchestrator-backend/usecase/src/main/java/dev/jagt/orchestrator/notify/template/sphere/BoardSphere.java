package dev.jagt.orchestrator.notify.template.sphere;

import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.service.log.BoardUrl;
import java.util.Locale;
import java.util.Optional;

/** The placeholders that stand for any point, a task-less one included. */
final class BoardSphere {

  private BoardSphere() {}

  static void declare(Declarations declarations, BoardUrl board) {
    declarations.add("title", Sphere.BOARD, subject -> Optional.of(titleOf(subject.sent())));
    declarations.add("body", Sphere.BOARD, subject -> Optional.of(subject.sent().body()));
    declarations.add("board", Sphere.BOARD, subject -> Optional.of(boardOf(board, subject.sent())));
  }

  private static String boardOf(BoardUrl board, Notification sent) {
    return sent.taskId() == null ? board.root() : board.ofTask(sent.taskId());
  }

  private static String titleOf(Notification sent) {
    return sent.title().isBlank() ? sent.topic().name().toLowerCase(Locale.ROOT) : sent.title();
  }
}
