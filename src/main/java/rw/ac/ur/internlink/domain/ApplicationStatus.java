package rw.ac.ur.internlink.domain;

public enum ApplicationStatus {
    SUBMITTED,
    UNDER_REVIEW,
    INTERVIEW,
    ACCEPTED,
    DECLINED,
    WITHDRAWN;

    public boolean isFinal() {
        return this == ACCEPTED || this == DECLINED || this == WITHDRAWN;
    }
}
