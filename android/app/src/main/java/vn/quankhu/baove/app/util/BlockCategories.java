package vn.quankhu.baove.app.util;

/** Bốn nhóm chặn, trùng enum BlockCategory của server. */
public final class BlockCategories {

    private BlockCategories() {}

    public static String label(String code) {
        if (code == null) return "Web cấm";
        switch (code) {
            case "GAMBLING": return "Cờ bạc";
            case "BETTING":  return "Cá độ";
            case "SCAM":     return "Lừa đảo";
            case "DRUG":     return "Ma túy";
            default:         return "Web cấm";
        }
    }

    /** Server từ chối cả lô sự kiện nếu gặp nhóm lạ, nên nhóm lạ gửi null. */
    public static String codeOrNull(String code) {
        return "Web cấm".equals(label(code)) ? null : code;
    }
}
