package vn.quankhu.baove.event.dto;

import java.util.List;

public record EventBatchRequest(
        String machineCode,
        String qrSignature,
        List<EventItem> events
) {}