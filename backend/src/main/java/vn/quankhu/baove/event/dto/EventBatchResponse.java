package vn.quankhu.baove.event.dto;

public record EventBatchResponse(int received, int accepted, int duplicated) {}