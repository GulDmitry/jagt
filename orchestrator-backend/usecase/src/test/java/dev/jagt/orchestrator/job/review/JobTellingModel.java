package dev.jagt.orchestrator.job.review;

import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.testing.FakeWindowInput;
import java.util.ArrayList;
import java.util.List;

final class JobTellingModel {

  private static final String REMINDER = "(still waiting)";
  private static final long HOUR_MILLIS = 3_600_000;

  private final JobFakesModel fakes;
  private final List<JobToldModel> sent = new ArrayList<>();
  private final List<JobSaidModel> said = new ArrayList<>();
  private int delivered;
  private int reviewed;
  private int typed;

  JobTellingModel(JobFakesModel fakes) {
    this.fakes = fakes;
  }

  void recorded(int version, int starts) {
    List<ChannelMessage> messages = fakes.getDriver().delivered();
    messages
        .subList(delivered, messages.size())
        .forEach(message ->
            sent.add(
                new JobToldModel(
                    String.valueOf(message.taskId()),
                    message.point(),
                    version,
                    message.title().endsWith(REMINDER)
                        ? fakes.getClock().millis() / HOUR_MILLIS
                        : JobToldModel.FIRST_TELLING)));
    delivered = messages.size();
    List<String> asked = fakes.getAssistants().reviewed();
    asked.subList(reviewed, asked.size()).stream()
        .distinct()
        .forEach(worktree ->
            sent.add(
                new JobToldModel(
                    "ABC-" + worktree.substring(2),
                    "master-review",
                    version,
                    JobToldModel.FIRST_TELLING)));
    reviewed = asked.size();
    List<FakeWindowInput.Typed> lines = fakes.getInput().typed();
    lines
        .subList(typed, lines.size())
        .forEach(
            line -> said.add(new JobSaidModel(line.taskId(), starts, version, line.message())));
    typed = lines.size();
  }

  List<JobToldModel> sent() {
    return List.copyOf(sent);
  }

  List<JobSaidModel> said() {
    return List.copyOf(said);
  }
}
