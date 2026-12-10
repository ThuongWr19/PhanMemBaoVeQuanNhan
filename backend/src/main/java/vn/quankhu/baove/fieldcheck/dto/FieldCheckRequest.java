package vn.quankhu.baove.fieldcheck.dto;

public record FieldCheckRequest(
        String machineCode,
        String qrSignature,
        String result,   // tùy chọn: OK | MISMATCH | OFFLINE
        String note
) {}