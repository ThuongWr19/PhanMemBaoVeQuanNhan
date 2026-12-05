package vn.quankhu.baove.app.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "pending_events")
public class EventEntity {
    @PrimaryKey
    @NonNull
    public String eventCode;
    public String eventType;
    public String severity;
    public String domain;
    public String category;
    public String occurredAt;
    public String detail;
    public long createdAtMs;
    public int attempts;

    public EventEntity(@NonNull String eventCode, String eventType, String severity,
                       String domain, String category, String occurredAt, String detail,
                       long createdAtMs) {
        this.eventCode = eventCode;
        this.eventType = eventType;
        this.severity = severity;
        this.domain = domain;
        this.category = category;
        this.occurredAt = occurredAt;
        this.detail = detail;
        this.createdAtMs = createdAtMs;
        this.attempts = 0;
    }
}