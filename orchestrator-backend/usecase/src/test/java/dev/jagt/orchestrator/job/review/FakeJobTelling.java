package dev.jagt.orchestrator.job.review;

import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.testing.FakeWindowInput;
import java.util.ArrayList;
import java.util.List;

final class FakeJobTelling {

  private final FakeJobFakes fakes;
  private final List<FakeJobTold> sent = new ArrayList<>();
  private final List<FakeJobSaid> said = new ArrayList<>();
  private int delivered;
  private int reviewed;
  private int typed;

  FakeJobTelling(FakeJobFakes fakes) {
    this.fakes = fakes;
  }

  void recorded(int version, int starts) {
    List<ChannelMessage> messages = fakes.getDriver().delivered();
    messages
        .subList(delivered, messages.size())
        .forEach(message ->
            sent.add(new FakeJobTold(String.valueOf(message.taskId()), message.point(), version)));
    delivered = messages.size();
    List<String> asked = fakes.getAssistants().reviewed();
    asked.subList(reviewed, asked.size()).stream()
        .distinct()
        .forEach(worktree ->
            sent.add(new FakeJobTold("ABC-" + worktree.substring(2), "master-review", version)));
    reviewed = asked.size();
    List<FakeWindowInput.Typed> lines = fakes.getInput().typed();
    lines
        .subList(typed, lines.size())
        .forEach(line -> said.add(new FakeJobSaid(line.taskId(), starts, version, line.message())));
    typed = lines.size();
  }

  List<FakeJobTold> sent() {
    return List.copyOf(sent);
  }

  List<FakeJobSaid> said() {
    return List.copyOf(said);
  }
}
