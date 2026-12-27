package com.schoolmanagement.accounting.domain.model;

/** DRAFT is never used by the posting service (journals are posted at once); REVERSED = cancelled by a reversing journal. */
public enum JournalStatus {
    DRAFT, POSTED, REVERSED
}
