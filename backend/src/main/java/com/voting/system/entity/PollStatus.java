package com.voting.system.entity;

/**
 * Poll lifecycle states: DRAFT -> SCHEDULED -> OPEN -> CLOSED -> ARCHIVED.
 */
public enum PollStatus {
    DRAFT,
    SCHEDULED,
    OPEN,
    CLOSED,
    ARCHIVED
}
