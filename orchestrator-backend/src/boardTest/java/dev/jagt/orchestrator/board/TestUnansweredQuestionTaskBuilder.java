package dev.jagt.orchestrator.board;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;

public record TestUnansweredQuestionTaskBuilder(TaskStateBuilder task, String question) {

  public static TestUnansweredQuestionTaskBuilder unansweredQuestion(
      TaskStateBuilder task, String question) {
    return new TestUnansweredQuestionTaskBuilder(task, question);
  }

  public TaskState build() {
    return task.standing(sb -> sb.message(question).report(AgentReport.QUESTION))
        .work(wb -> wb.master(Master.defaults().withUnanswered(Turn.digestOf(question))))
        .build();
  }
}
