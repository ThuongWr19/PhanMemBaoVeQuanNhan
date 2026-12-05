package vn.quankhu.baove.app.api.dto;

public class EventItemDto {
    public String eventCode;
    public String eventType;
    public String severity;
    public String domain;
    public String category;
    public String occurredAt;   // ISO 8601
    public String detail;       // JSON string

    public EventItemDto() {}

    public EventItemDto(String eventCode, String eventType, String severity,
                        String domain, String category, String occurredAt, String detail) {
        this.eventCode = eventCode;
        this.eventType = eventType;
        this.severity = severity;
        this.domain = domain;
        this.category = category;
        this.occurredAt = occurredAt;
        this.detail = detail;
    }
}