package dev.jagt.orchestrator.flow.deploy;

import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.deploy.Deployment;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** What a deploy did, as data; {@link TaskReducer} is the one place that records it. */
public sealed interface DeployStep {

  Deployment applyTo(Deployment deployment, long now);

  record Opened(List<Deployment.Target> targets) implements DeployStep {
    @Override
    public Deployment applyTo(Deployment deployment, long now) {
      return Deployment.defaults()
          .withPressedAt(now)
          .withTargets(
              targets.stream()
                  .map(target ->
                      deployment.targets().stream()
                          .filter(earlier -> earlier.project().equals(target.project()))
                          .findFirst()
                          .map(target::carrying)
                          .orElse(target))
                  .toList());
    }
  }

  record Merged(String project, String sha) implements DeployStep {
    @Override
    public Deployment applyTo(Deployment deployment, long now) {
      return deployment.withTarget(project, target -> target.merged(sha).withConflict(null));
    }
  }

  record Fixed(String project, String sha) implements DeployStep {
    @Override
    public Deployment applyTo(Deployment deployment, long now) {
      return deployment.withTarget(project, target -> target.withFix(sha).withConflict(null));
    }
  }

  record Conflicted(String project, Deployment.Cause cause) implements DeployStep {
    @Override
    public Deployment applyTo(Deployment deployment, long now) {
      int index = deployment.indexOf(project);
      return index < 0
          ? deployment
          : deployment
              .withTarget(project, target -> target.withConflict(Conflict.of(cause, now)))
              .withAt(index);
    }
  }

  /** The red pipelines holding the deploy disproved by a later green one: their conflicts end. */
  record RedDisproved() implements DeployStep {
    @Override
    public Deployment applyTo(Deployment deployment, long now) {
      return deployment.withTargets(
          deployment.targets().stream()
              .map(target ->
                  target.progress().conflict() != null
                          && target.progress().conflict().cause() == Deployment.Cause.RED_PIPELINE
                      ? target.withConflict(null)
                      : target)
              .toList());
    }
  }

  record Pushed(String project, long at) implements DeployStep {
    @Override
    public Deployment applyTo(Deployment deployment, long now) {
      int index = deployment.indexOf(project);
      return index < 0
          ? deployment
          : deployment
              .withTarget(project, target -> target.withPushedAt(at))
              .withAt(Math.max(deployment.at(), index + 1));
    }
  }

  record Blocked(String project) implements DeployStep {
    @Override
    public Deployment applyTo(Deployment deployment, long now) {
      return deployment.withTarget(project, Deployment.Target::withBlocked);
    }
  }

  record Reverted(String project, String sha) implements DeployStep {
    @Override
    public Deployment applyTo(Deployment deployment, long now) {
      return deployment.withTarget(project, target -> target.withReverted(sha));
    }
  }

  record Discarded(String project) implements DeployStep {
    @Override
    public Deployment applyTo(Deployment deployment, long now) {
      return deployment.withTarget(project, target -> target.withConflict(null));
    }
  }

  record Dropped(String project) implements DeployStep {
    @Override
    public Deployment applyTo(Deployment deployment, long now) {
      List<Deployment.Target> kept =
          deployment.targets().stream()
              .filter(target -> target.landed() || !target.project().equals(project))
              .map(target -> target.project().equals(project) ? target.withConflict(null) : target)
              .toList();
      return deployment
          .withTargets(kept)
          .withAt(unpushed(deployment) ? deployment.indexOf(project) : kept.size());
    }

    private boolean unpushed(Deployment deployment) {
      return deployment
          .conflictedTarget()
          .filter(target -> target.project().equals(project))
          .map(target -> target.progress().conflict())
          .filter(conflict -> conflict.cause() == Deployment.Cause.MERGE)
          .isPresent();
    }
  }

  /** The pipeline on every landed target's tip read green. */
  record Green() implements DeployStep {
    @Override
    public Deployment applyTo(Deployment deployment, long now) {
      return deployment.withTargets(
          deployment.targets().stream()
              .map(target -> target.landed() ? target.withGreen() : target)
              .toList());
    }
  }

  record Asked(String digest) implements DeployStep {
    @Override
    public Deployment applyTo(Deployment deployment, long now) {
      return deployment.withAskedDigest(digest);
    }
  }

  /**
   * Which landed targets settled with no pipeline listed on their tip: {@code projects}, and no
   * other.
   */
  record Bare(List<String> projects) implements DeployStep {
    @Override
    public Deployment applyTo(Deployment deployment, long now) {
      return deployment.withTargets(
          deployment.targets().stream()
              .map(target -> target.withBare(projects.contains(target.project())))
              .toList());
    }
  }

  /**
   * A read of the deploy's pipelines that could not list the one on {@code unread}'s tip, null
   * where it listed every one.
   */
  record ReadOn(@Nullable String unread) implements DeployStep {
    @Override
    public Deployment applyTo(Deployment deployment, long now) {
      return deployment.withTargets(
          deployment.targets().stream()
              .map(target -> target.withUnread(target.project().equals(unread)))
              .toList());
    }
  }

  /** A red the code owns read in {@code project}'s pipeline at {@code url}, its re-run owed. */
  record RedRead(String project, String url) implements DeployStep {
    @Override
    public Deployment applyTo(Deployment deployment, long now) {
      return deployment.withTarget(project, target -> target.withRedRead(url));
    }
  }

  /** The pipeline of {@code tip} in {@code project} re-run once. */
  record Retried(String project, String tip) implements DeployStep {
    @Override
    public Deployment applyTo(Deployment deployment, long now) {
      return deployment.withTarget(project, target -> target.withRetried(tip));
    }
  }

  record Seen(Conflict.Progress progress) implements DeployStep {
    @Override
    public Deployment applyTo(Deployment deployment, long now) {
      return deployment.withConflict(conflict -> conflict.seen(progress, now));
    }
  }

  /**
   * The standing conflict's stall put to the Master: its clock starts over, and the Master is not
   * asked of it again.
   */
  record Referred() implements DeployStep {
    @Override
    public Deployment applyTo(Deployment deployment, long now) {
      return deployment.withConflict(conflict -> conflict.askedAt(now));
    }
  }

  record Told(String reason) implements DeployStep {
    @Override
    public Deployment applyTo(Deployment deployment, long now) {
      return deployment.withConflict(conflict -> conflict.toldAt(now, reason));
    }
  }

  record Held(long stopAt) implements DeployStep {
    @Override
    public Deployment applyTo(Deployment deployment, long now) {
      return deployment.withConflict(conflict -> conflict.heldBy(stopAt));
    }
  }

  record Cleared() implements DeployStep {
    @Override
    public Deployment applyTo(Deployment deployment, long now) {
      return deployment
          .conflictedTarget()
          .map(Deployment.Target::project)
          .map(project -> deployment.withTarget(project, target -> target.withConflict(null)))
          .orElse(deployment);
    }
  }
}
