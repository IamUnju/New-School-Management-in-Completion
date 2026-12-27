package com.schoolmanagement.finance.domain.model;

/** Who a fee category is charged to. OPTIONAL categories are charged only to subscribed students. */
public enum AppliesTo {
    ALL,
    BOARDERS,
    DAY_SCHOLARS,
    OPTIONAL;

    /** Whether a student with these attributes is charged this category. */
    public boolean charges(boolean boarder, boolean subscribed) {
        return switch (this) {
            case ALL -> true;
            case BOARDERS -> boarder;
            case DAY_SCHOLARS -> !boarder;
            case OPTIONAL -> subscribed;
        };
    }
}
