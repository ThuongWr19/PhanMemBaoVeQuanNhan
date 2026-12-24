package vn.quankhu.baove.app.api.dto;

public class FieldCheckRequestDto {
    public String machineCode;
    public String qrSignature;
    public String result;   // null = để server kết luận | OFFLINE
    public String note;

    public FieldCheckRequestDto() {}

    public FieldCheckRequestDto(String machineCode, String qrSignature, String result, String note) {
        this.machineCode = machineCode;
        this.qrSignature = qrSignature;
        this.result = result;
        this.note = note;
    }
}