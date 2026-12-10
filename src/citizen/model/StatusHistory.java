package citizen.model;

import java.time.LocalDateTime;

/** One row of complaint_status_history. */
public class StatusHistory {
    private final String        oldStatus;
    private final String        newStatus;
    private final String        changedBy;    // admin name, or null = citizen/system
    private final String        remarks;
    private final LocalDateTime changedAt;

    public StatusHistory(String oldStatus, String newStatus, String changedBy,
                         String remarks, LocalDateTime changedAt) {
        this.oldStatus = oldStatus; this.newStatus = newStatus; this.changedBy = changedBy;
        this.remarks = remarks; this.changedAt = changedAt;
    }
    public String        getOldStatus() { return oldStatus; }
    public String        getNewStatus() { return newStatus; }
    public String        getChangedBy() { return changedBy; }
    public String        getRemarks()   { return remarks; }
    public LocalDateTime getChangedAt() { return changedAt; }
}
