package com.petcare.backend.error

class InvalidRecurrenceRuleException(rule: String) : RuntimeException(
    "Invalid recurrence rule: \"$rule\". " +
        "Expected format UNIT:INTERVAL, e.g. MONTHLY:1, WEEKLY:2, DAILY:1, YEARLY:1",
)
