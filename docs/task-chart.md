# The task lifecycle chart

```mermaid
stateDiagram-v2
    state lifecycle {
        state "NEW" as lifecycle_NEW
        state "PLAN_PENDING" as lifecycle_PLAN_PENDING
        state "IN_PROGRESS" as lifecycle_IN_PROGRESS
        state "VERIFYING" as lifecycle_VERIFYING
        state "REVIEW_PENDING" as lifecycle_REVIEW_PENDING
        state "SHIPPING" as lifecycle_SHIPPING
        state "CI_POLLING" as lifecycle_CI_POLLING
        state "CI_FAILED" as lifecycle_CI_FAILED
        state "REVIEWED" as lifecycle_REVIEWED
        state "APPROVED" as lifecycle_APPROVED
        state "DEPLOY_CONFLICT" as lifecycle_DEPLOY_CONFLICT
        state "DEPLOYED" as lifecycle_DEPLOYED
        state "REVERTED" as lifecycle_REVERTED
        state "DONE" as lifecycle_DONE
        [*] --> lifecycle_NEW
        state "all but NEW, PLAN_PENDING, APPROVED, DEPLOY_CONFLICT, DONE" as lifecycle_from_1
        lifecycle_from_1 --> lifecycle_CI_POLLING : ship OK
        state "all but NEW, PLAN_PENDING, APPROVED, DEPLOY_CONFLICT, DONE" as lifecycle_from_2
        lifecycle_from_2 --> lifecycle_SHIPPING : ship RELAYED
        lifecycle_PLAN_PENDING --> lifecycle_IN_PROGRESS : approve-plan RELAYED
        state "all but PLAN_PENDING, DEPLOY_CONFLICT, DEPLOYED, REVERTED, DONE" as lifecycle_from_4
        lifecycle_from_4 --> lifecycle_IN_PROGRESS : add-repo RELAYED
        lifecycle_PLAN_PENDING --> lifecycle_PLAN_PENDING : remove-repo RELAYED
        lifecycle_IN_PROGRESS --> lifecycle_IN_PROGRESS : remove-repo RELAYED
        lifecycle_VERIFYING --> lifecycle_VERIFYING : remove-repo RELAYED
        lifecycle_REVIEW_PENDING --> lifecycle_REVIEW_PENDING : remove-repo RELAYED
        lifecycle_SHIPPING --> lifecycle_SHIPPING : remove-repo RELAYED
        lifecycle_CI_POLLING --> lifecycle_CI_POLLING : remove-repo RELAYED
        lifecycle_CI_FAILED --> lifecycle_CI_FAILED : remove-repo RELAYED
        lifecycle_REVIEWED --> lifecycle_REVIEWED : remove-repo RELAYED
        lifecycle_APPROVED --> lifecycle_APPROVED : remove-repo RELAYED
        lifecycle_DEPLOYED --> lifecycle_DEPLOYED : remove-repo RELAYED
        lifecycle_REVERTED --> lifecycle_REVERTED : remove-repo RELAYED
        lifecycle_IN_PROGRESS --> lifecycle_IN_PROGRESS : hand-off RELAYED
        lifecycle_VERIFYING --> lifecycle_VERIFYING : hand-off RELAYED
        lifecycle_REVIEW_PENDING --> lifecycle_REVIEW_PENDING : hand-off RELAYED
        lifecycle_SHIPPING --> lifecycle_SHIPPING : hand-off RELAYED
        lifecycle_CI_POLLING --> lifecycle_CI_POLLING : hand-off RELAYED
        lifecycle_CI_FAILED --> lifecycle_CI_FAILED : hand-off RELAYED
        lifecycle_REVIEWED --> lifecycle_REVIEWED : hand-off RELAYED
        lifecycle_APPROVED --> lifecycle_APPROVED : hand-off RELAYED
        lifecycle_DEPLOY_CONFLICT --> lifecycle_DEPLOY_CONFLICT : hand-off RELAYED
        lifecycle_DEPLOYED --> lifecycle_DEPLOYED : hand-off RELAYED
        lifecycle_REVERTED --> lifecycle_REVERTED : hand-off RELAYED
        lifecycle_DEPLOY_CONFLICT --> lifecycle_DEPLOY_CONFLICT : revert RELAYED
        lifecycle_DEPLOYED --> lifecycle_DEPLOYED : revert RELAYED
        state "REVIEW_PENDING, CI_POLLING, CI_FAILED, REVIEWED, APPROVED, DEPLOY_CONFLICT, DEPLOYED" as lifecycle_from_5
        lifecycle_from_5 --> lifecycle_DEPLOYED : deploy OK
        state "REVIEW_PENDING, CI_POLLING, CI_FAILED, REVIEWED, APPROVED, DEPLOY_CONFLICT, DEPLOYED" as lifecycle_from_6
        lifecycle_from_6 --> lifecycle_DEPLOY_CONFLICT : deploy CONFLICT
        state "all but DONE" as lifecycle_from_7
        lifecycle_from_7 --> lifecycle_REVERTED : revert OK
        state "REVIEW_PENDING, CI_POLLING, CI_FAILED, REVIEWED, APPROVED, DEPLOY_CONFLICT, DEPLOYED" as lifecycle_from_8
        lifecycle_from_8 --> lifecycle_DEPLOY_CONFLICT : revert CONFLICT
        state "all but DEPLOY_CONFLICT, DONE" as lifecycle_from_9
        lifecycle_from_9 --> lifecycle_DEPLOYED : revert PARTIAL
        state "all but DONE" as lifecycle_from_10
        lifecycle_from_10 --> lifecycle_DONE : done GONE
        state "IN_PROGRESS, REVIEW_PENDING" as lifecycle_from_11
        lifecycle_from_11 --> lifecycle_from_11 : offers ship
        lifecycle_VERIFYING --> lifecycle_VERIFYING : offers ship
        lifecycle_SHIPPING --> lifecycle_SHIPPING : offers ship
        state "CI_POLLING, CI_FAILED, REVIEWED, DEPLOYED, REVERTED" as lifecycle_from_14
        lifecycle_from_14 --> lifecycle_from_14 : offers ship
        lifecycle_PLAN_PENDING --> lifecycle_PLAN_PENDING : offers approve-plan
        state "all but DONE" as lifecycle_from_16
        lifecycle_from_16 --> lifecycle_from_16 : offers add-repo
        state "all but NEW, DEPLOY_CONFLICT, DONE" as lifecycle_from_17
        lifecycle_from_17 --> lifecycle_from_17 : offers remove-repo
        state "all but NEW, PLAN_PENDING, DONE" as lifecycle_from_18
        lifecycle_from_18 --> lifecycle_from_18 : offers hand-off
        state "all but NEW, DONE" as lifecycle_from_19
        lifecycle_from_19 --> lifecycle_from_19 : offers run
        state "all" as lifecycle_from_20
        lifecycle_from_20 --> lifecycle_from_20 : offers sweep
        lifecycle_DEPLOY_CONFLICT --> lifecycle_DEPLOY_CONFLICT : offers deploy
        state "REVIEW_PENDING, CI_POLLING, CI_FAILED, DEPLOYED" as lifecycle_from_22
        lifecycle_from_22 --> lifecycle_from_22 : offers deploy
        lifecycle_APPROVED --> lifecycle_APPROVED : offers deploy
        lifecycle_REVIEWED --> lifecycle_REVIEWED : offers deploy
        lifecycle_REVIEW_PENDING --> lifecycle_REVIEW_PENDING : offers deploy
        state "DEPLOY_CONFLICT, DEPLOYED" as lifecycle_from_26
        lifecycle_from_26 --> lifecycle_from_26 : offers revert
        state "all but DEPLOY_CONFLICT, DEPLOYED" as lifecycle_from_27
        lifecycle_from_27 --> lifecycle_from_27 : offers revert
        state "all" as lifecycle_from_28
        lifecycle_from_28 --> lifecycle_from_28 : offers trust
        state "all" as lifecycle_from_29
        lifecycle_from_29 --> lifecycle_from_29 : offers approve-post
        state "all" as lifecycle_from_30
        lifecycle_from_30 --> lifecycle_from_30 : offers shelve
        state "all but NEW, PLAN_PENDING, DONE" as lifecycle_from_31
        lifecycle_from_31 --> lifecycle_from_31 : offers pause
        state "all" as lifecycle_from_32
        lifecycle_from_32 --> lifecycle_from_32 : offers lift
        state "all but DONE" as lifecycle_from_33
        lifecycle_from_33 --> lifecycle_from_33 : offers scenarios
        state "all" as lifecycle_from_34
        lifecycle_from_34 --> lifecycle_from_34 : offers focus
        state "all" as lifecycle_from_35
        lifecycle_from_35 --> lifecycle_from_35 : offers code
        state "all" as lifecycle_from_36
        lifecycle_from_36 --> lifecycle_from_36 : offers diff
        state "all" as lifecycle_from_37
        lifecycle_from_37 --> lifecycle_from_37 : offers respawn
        state "all but NEW, DONE" as lifecycle_from_38
        lifecycle_from_38 --> lifecycle_from_38 : offers refresh
        state "all" as lifecycle_from_39
        lifecycle_from_39 --> lifecycle_from_39 : offers done
        state "NEW, PLAN_PENDING, IN_PROGRESS" as lifecycle_from_40
        lifecycle_from_40 --> lifecycle_PLAN_PENDING : report PLAN_PENDING
        state "all but DEPLOY_CONFLICT, REVERTED, DONE" as lifecycle_from_41
        lifecycle_from_41 --> lifecycle_IN_PROGRESS : report IN_PROGRESS
        lifecycle_DEPLOY_CONFLICT --> lifecycle_DEPLOY_CONFLICT : report IN_PROGRESS
        lifecycle_REVERTED --> lifecycle_REVERTED : report IN_PROGRESS
        state "all but DEPLOY_CONFLICT, REVERTED, DONE" as lifecycle_from_42
        lifecycle_from_42 --> lifecycle_VERIFYING : report REVIEW_PENDING owing verification
        state "all but DEPLOY_CONFLICT, REVERTED, DONE" as lifecycle_from_43
        lifecycle_from_43 --> lifecycle_REVIEW_PENDING : report REVIEW_PENDING
        lifecycle_DEPLOY_CONFLICT --> lifecycle_DEPLOY_CONFLICT : report REVIEW_PENDING
        lifecycle_REVERTED --> lifecycle_REVERTED : report REVIEW_PENDING
        state "NEW, PLAN_PENDING, IN_PROGRESS" as lifecycle_from_44
        lifecycle_from_44 --> lifecycle_VERIFYING : report SHIPPING owing verification
        state "all but DEPLOY_CONFLICT, REVERTED, DONE" as lifecycle_from_45
        lifecycle_from_45 --> lifecycle_SHIPPING : report SHIPPING
        lifecycle_DEPLOY_CONFLICT --> lifecycle_DEPLOY_CONFLICT : report SHIPPING
        lifecycle_REVERTED --> lifecycle_REVERTED : report SHIPPING
        state "NEW, IN_PROGRESS" as lifecycle_from_46
        lifecycle_from_46 --> lifecycle_VERIFYING : report CI_POLLING owing verification
        state "NEW, IN_PROGRESS, REVIEW_PENDING, SHIPPING, CI_POLLING, CI_FAILED" as lifecycle_from_47
        lifecycle_from_47 --> lifecycle_CI_POLLING : report CI_POLLING
        state "NEW, PLAN_PENDING, IN_PROGRESS" as lifecycle_from_48
        lifecycle_from_48 --> lifecycle_VERIFYING : report CI_FAILED owing verification
        state "all but DEPLOY_CONFLICT, REVERTED, DONE" as lifecycle_from_49
        lifecycle_from_49 --> lifecycle_CI_FAILED : report CI_FAILED
        lifecycle_DEPLOY_CONFLICT --> lifecycle_DEPLOY_CONFLICT : report CI_FAILED
        lifecycle_REVERTED --> lifecycle_REVERTED : report CI_FAILED
        lifecycle_CI_POLLING --> lifecycle_CI_FAILED : always
        lifecycle_REVIEWED --> lifecycle_CI_FAILED : always
        lifecycle_APPROVED --> lifecycle_CI_FAILED : always
        lifecycle_IN_PROGRESS --> lifecycle_REVIEWED : always
        lifecycle_CI_POLLING --> lifecycle_REVIEWED : always
        lifecycle_CI_FAILED --> lifecycle_REVIEWED : always
        lifecycle_APPROVED --> lifecycle_REVIEWED : always
        lifecycle_IN_PROGRESS --> lifecycle_APPROVED : always
        lifecycle_CI_POLLING --> lifecycle_APPROVED : always
        lifecycle_CI_FAILED --> lifecycle_APPROVED : always
        lifecycle_REVIEWED --> lifecycle_APPROVED : always
        lifecycle_DEPLOYED --> lifecycle_DEPLOY_CONFLICT : always
        lifecycle_DEPLOY_CONFLICT --> lifecycle_DEPLOYED : always
        lifecycle_DEPLOY_CONFLICT --> lifecycle_DEPLOYED : conflicted repository left
        lifecycle_DEPLOY_CONFLICT --> lifecycle_REVIEWED : conflicted repository left, nothing landed
        lifecycle_IN_PROGRESS --> lifecycle_DEPLOYED : acceptance round declined
        lifecycle_VERIFYING --> lifecycle_REVIEW_PENDING : verified
        lifecycle_VERIFYING --> lifecycle_IN_PROGRESS : verification failed
        lifecycle_DONE --> [*]
    }
```
