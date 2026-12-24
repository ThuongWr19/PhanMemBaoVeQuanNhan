package vn.quankhu.baove.app.util;

/** Nội dung mã QR kiểm tra tại chỗ: "machineCode|chữ ký". Bản app cũ chỉ có machineCode. */
public final class QrPayload {

    public final String machineCode;
    public final String signature; // null nếu QR không kèm chữ ký

    private QrPayload(String machineCode, String signature) {
        this.machineCode = machineCode;
        this.signature = signature;
    }

    public static String encode(String machineCode, String signature) {
        return signature == null || signature.isEmpty() ? machineCode : machineCode + "|" + signature;
    }

    /** @return null nếu không phải QR của app */
    public static QrPayload parse(String raw) {
        if (raw == null) return null;
        String[] parts = raw.trim().split("\\|", 2);
        String code = parts[0].trim();
        if (!code.matches("[A-Za-z0-9-]{8,64}")) return null;
        String sig = parts.length < 2 || parts[1].trim().isEmpty() ? null : parts[1].trim();
        return new QrPayload(code, sig);
    }
}
