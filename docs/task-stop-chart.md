# The task stop chart

```mermaid
stateDiagram-v2
    state stop {
        state "NONE" as stop_NONE
        state "LIFT" as stop_LIFT
        state "HOST_READ" as stop_HOST_READ
        state "SESSION_REPORT" as stop_SESSION_REPORT
        state "DEPLOY_READ" as stop_DEPLOY_READ
        state "INPUT_READ" as stop_INPUT_READ
        state "VERIFY_READ" as stop_VERIFY_READ
        state "OWNED" as stop_OWNED
        state "PAUSE" as stop_PAUSE
        [*] --> stop_NONE
        stop_NONE --> stop_NONE : lift
        stop_NONE --> stop_LIFT : stop ending on LIFT
        stop_LIFT --> stop_NONE : lift
        stop_LIFT --> stop_NONE : escalate
        stop_LIFT --> stop_NONE : LIFT ends it
        stop_LIFT --> stop_NONE : a new request voids it
        stop_NONE --> stop_HOST_READ : stop ending on HOST_READ
        stop_HOST_READ --> stop_NONE : lift
        stop_HOST_READ --> stop_NONE : HOST_READ ends it
        stop_HOST_READ --> stop_NONE : a new request voids it
        stop_NONE --> stop_SESSION_REPORT : stop ending on SESSION_REPORT
        stop_SESSION_REPORT --> stop_NONE : lift
        stop_SESSION_REPORT --> stop_NONE : SESSION_REPORT ends it
        stop_SESSION_REPORT --> stop_NONE : a new request voids it
        stop_NONE --> stop_DEPLOY_READ : stop ending on DEPLOY_READ
        stop_DEPLOY_READ --> stop_NONE : lift
        stop_DEPLOY_READ --> stop_NONE : DEPLOY_READ ends it
        stop_DEPLOY_READ --> stop_NONE : a new request voids it
        stop_NONE --> stop_INPUT_READ : stop ending on INPUT_READ
        stop_INPUT_READ --> stop_NONE : lift
        stop_INPUT_READ --> stop_NONE : INPUT_READ ends it
        stop_INPUT_READ --> stop_NONE : a new request voids it
        stop_NONE --> stop_VERIFY_READ : stop ending on VERIFY_READ
        stop_VERIFY_READ --> stop_NONE : lift
        stop_VERIFY_READ --> stop_NONE : VERIFY_READ ends it
        stop_VERIFY_READ --> stop_NONE : a new request voids it
        stop_NONE --> stop_OWNED : stop ending on OWNED
        stop_OWNED --> stop_NONE : lift
        stop_OWNED --> stop_NONE : escalate
        stop_OWNED --> stop_NONE : OWNED ends it
        stop_OWNED --> stop_NONE : a new request voids it
        stop_NONE --> stop_PAUSE : stop ending on PAUSE
        stop_PAUSE --> stop_NONE : lift
        stop_LIFT --> stop_OWNED : a loop left unlifted is no one's
        stop_SESSION_REPORT --> stop_OWNED : a loop left unlifted is no one's
        stop_HOST_READ --> stop_NONE : always
        stop_NONE --> stop_NONE : triaged
        stop_LIFT --> stop_LIFT : triaged
        stop_HOST_READ --> stop_HOST_READ : triaged
        stop_SESSION_REPORT --> stop_SESSION_REPORT : triaged
        stop_DEPLOY_READ --> stop_DEPLOY_READ : triaged
        stop_INPUT_READ --> stop_INPUT_READ : triaged
        stop_VERIFY_READ --> stop_VERIFY_READ : triaged
        stop_OWNED --> stop_OWNED : triaged
        stop_PAUSE --> stop_PAUSE : triaged
    }
```
