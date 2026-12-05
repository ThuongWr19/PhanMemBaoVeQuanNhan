package vn.quankhu.baove.app.api.dto;

import java.util.List;

public class EventBatchRequest {
    public String machineCode;
    public String qrSignature;
    public List<EventItemDto> events;

    public EventBatchRequest() {}

    public EventBatchRequest(String machineCode, String qrSignature, List<EventItemDto> events) {
        this.machineCode = machineCode;
        this.qrSignature = qrSignature;
        this.events = events;
    }
}