# The task plan chart

```mermaid
stateDiagram-v2
    state plan {
        state "OPEN" as plan_OPEN
        state "CLOSED" as plan_CLOSED
        state "REQUIRED" as plan_REQUIRED
        [*] --> plan_OPEN
        plan_OPEN --> plan_CLOSED : autoplan
        plan_OPEN --> plan_REQUIRED : plan mode
        plan_CLOSED --> plan_REQUIRED : plan mode
        plan_CLOSED --> plan_OPEN : no plan declared
        plan_CLOSED --> plan_CLOSED : approval asked
        plan_CLOSED --> plan_OPEN : plan approved
        plan_REQUIRED --> plan_REQUIRED : approval asked
        plan_REQUIRED --> plan_OPEN : plan approved
        plan_CLOSED --> plan_OPEN : round past the plan
        plan_OPEN --> plan_OPEN : told
        plan_CLOSED --> plan_CLOSED : told
        plan_REQUIRED --> plan_REQUIRED : told
        plan_OPEN --> plan_OPEN : told point
        plan_CLOSED --> plan_CLOSED : told point
        plan_REQUIRED --> plan_REQUIRED : told point
        plan_OPEN --> plan_OPEN : untold
        plan_CLOSED --> plan_CLOSED : untold
        plan_REQUIRED --> plan_REQUIRED : untold
    }
```
