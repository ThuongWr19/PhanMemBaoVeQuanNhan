package vn.quankhu.baove.app.api.dto;

public class AppVersionDto {
    public Integer versionCode;  // null khi chưa phát hành bản nào
    public String versionName;
    public String releaseNote;
    public Boolean mandatory;
    public String downloadUrl;
}
