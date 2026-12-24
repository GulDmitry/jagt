package dev.jagt.orchestrator.command.builtin;

import dev.jagt.orchestrator.command.GlobalCommand;
import dev.jagt.orchestrator.command.ReviewRepliesReport;
import dev.jagt.orchestrator.flow.view.TaskView;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RepliesCommand implements GlobalCommand {

  private final ReviewRepliesReport replies;
  private final ReplyPosts posts;

  @Override
  public String id() {
    return "replies";
  }

  @Override
  public int rank() {
    return 20;
  }

  @Override
  public String hint() {
    return "the answers a round drafted, comment by comment, before `ship` posts them";
  }

  @Override
  public List<String> usage() {
    return List.of("replies [task]");
  }

  @Override
  public boolean report() {
    return true;
  }

  @Override
  public boolean aboutOneTask() {
    return true;
  }

  @Override
  public String part() {
    return "round";
  }

  @Override
  public boolean offeredOn(TaskView task) {
    return task.draftedReplies();
  }

  @Override
  public String run(String tail) {
    return replies.render(tail);
  }

  @Override
  public String run(String tail, String body) {
    return body.isBlank() ? run(tail) : posts.press(tail, body);
  }
}
