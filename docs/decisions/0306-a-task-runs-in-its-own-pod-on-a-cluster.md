# 0306 — A task runs in its own pod on a cluster

[← decisions](README.md) · rule: [`server-environment`](../../openspec/specs/server-environment/spec.md) · on
[0130](0130-every-third-party-is-a-configured-seam.md), [0179](0179-the-kubernetes-pod-is-restricted-and-its-jvm-sized.md),
[0281](0281-a-port-is-split-into-roles-a-driver-composes.md)

## Status

Proposed 2026-12-23. Nothing is built until the owner accepts it.

## Context

- One pod runs jagt and every session; one session's build out of memory stops every other.
- A restricted cluster gives no privileged pod, no own cgroup per process and no container daemon.

## Decision

- **Seam**: `orchestrator.runner` chooses where a session lives: `local` (default, today's host) or `pod` (a pod per task).
  - A port split in roles: `place(task)` answers ready, pending or refused with its cause; `release(task)` names its ending.
  - The window roles keep their driver; under `pod` each tmux call runs in the task's pod through the cluster's exec API.
  - Reaping a worktree's processes is the pod's deletion. A pod killed for memory is that task's failure, its cause named.
  - An unreachable cluster API is jagt's reach, one mark on the board's head.
  - jagt starts no daemon and reaches no socket: its service account may create, exec into and delete pods in its namespace alone.
- **Pod template**: a file beside `examples/kubernetes.yml`, restricted Pod Security Standard, the organisation's image.
  - Memory and CPU limits per task pod; the kernel's out-of-memory kill stays inside that pod.
  - The worktree is a sub-path of the shared data volume, mounted at the same path as in jagt's pod; so is the repository's git folder.
  - Only the task's credentials: the agent's login and the project's session keys, each a Secret; never the Master token.
  - A warm pool is placeholder pods at the lowest priority, keeping the image on a node and its capacity reserved.
    A task pod preempts one; a volume cannot be mounted into a running pod, so no pod is reused across tasks.
- **Board and `state.json`**: both stay in jagt's pod alone; the session reaches them only through `/mcp` on jagt's service.
  - Each task pod gets a token minted for its task; `CallerScope` matches it to the worktree it names.
  - The board's screen and keys reach the session host through the same exec as the window roles.
  - A network policy lets a task pod reach jagt's port, the code host and the model's API, nothing else.
- **Cost** (estimates, unmeasured): memory reserved is (warm + running tasks) × the task pod's request.
  - One exec per running pod per job tick replaces one local window list.
  - A start costs a pod's scheduling: seconds with the image on the node; the measured figure is unknown.

## Rejected

- A per-task volume holding a clone: every git read jagt makes becomes an exec.
- A warm pod mounting the whole volume: it reads every task's worktree and the Master token.
- A limit per window inside one pod: a restricted pod cannot create cgroups.
- Only the verify command in its own pod: a session's own inner-loop build still shares the pod.

## Reopen when

- The cluster offers no read-write-many storage class: the worktree then moves to a volume per task.
- A code host grants a credential scoped to one branch: the session's push key narrows to it.
- A measured pod start past 60 s makes the warm pool hold ready pods instead.
