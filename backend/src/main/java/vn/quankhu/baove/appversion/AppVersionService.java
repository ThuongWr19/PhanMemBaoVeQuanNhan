package vn.quankhu.baove.appversion;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class AppVersionService {
    private static final Logger log = LoggerFactory.getLogger(AppVersionService.class);

    private final AppVersionRepository repo;

    @Value("${app.upload.apk-dir:./apks}")
    private String apkDir;

    public AppVersionService(AppVersionRepository repo) {
        this.repo = repo;
    }

    public AppVersion uploadVersion(Integer versionCode, String versionName,
                                    String releaseNotes, Boolean mandatory,
                                    Long publishedBy, MultipartFile file) {
        if (repo.existsByVersionCode(versionCode)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Version code đã tồn tại");
        }
        if (versionCode == null || versionCode <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "versionCode không hợp lệ");
        }
        if (versionName == null || versionName.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu versionName");
        }

        String filename = saveFile(file);
        String checksum = computeSha256(file);

        AppVersion v = new AppVersion();
        v.setVersionCode(versionCode);
        v.setVersionName(versionName.trim());
        v.setReleaseNotes(releaseNotes == null ? "" : releaseNotes);
        v.setMandatory(mandatory != null && mandatory);
        v.setPublishedBy(publishedBy);
        v.setChecksumSha256(checksum);
        v.setFileUrl("/api/public/app-version/download/" + filename);

        AppVersion saved = repo.save(v);
        log.info("[APP_VERSION] Published v{} ({}) checksum={}",
                saved.getVersionCode(), saved.getVersionName(), saved.getChecksumSha256());
        return saved;
    }

    private String saveFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File APK rỗng");
        }
        String originalName = file.getOriginalFilename();
        if (originalName == null || !originalName.toLowerCase().endsWith(".apk")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Chỉ chấp nhận file .apk");
        }
        try {
            Path dir = Paths.get(apkDir).toAbsolutePath().normalize();
            Files.createDirectories(dir);
            String uniqueName = UUID.randomUUID().toString() + ".apk";
            Path target = dir.resolve(uniqueName);
            Files.write(target, file.getBytes());
            log.info("[APP_VERSION] Saved APK to {}", target);
            return uniqueName;
        } catch (IOException e) {
            log.error("[APP_VERSION] Save failed", e);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Lỗi lưu file: " + e.getMessage());
        }
    }

    /** Đường dẫn file APK đã lưu; chặn tên file trỏ ra ngoài thư mục. */
    public Path resolveApk(String filename) {
        Path dir = Paths.get(apkDir).toAbsolutePath().normalize();
        Path file = dir.resolve(filename).normalize();
        if (!file.startsWith(dir)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy file");
        }
        return file;
    }

    /** Tính SHA-256 khớp cột checksum_sha256 (NOT NULL). */
    private String computeSha256(MultipartFile file) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(file.getBytes());
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Không tính được checksum: " + e.getMessage());
        }
    }

    public Map<String, Object> getLatestVersion() {
        return repo.findTopByOrderByVersionCodeDesc().map(v -> {
            Map<String, Object> result = new HashMap<>();
            result.put("versionCode", v.getVersionCode());
            result.put("versionName", v.getVersionName());
            result.put("releaseNote", v.getReleaseNotes() == null ? "" : v.getReleaseNotes());
            result.put("mandatory", v.getMandatory());
            result.put("checksumSha256", v.getChecksumSha256());
            result.put("downloadUrl", v.getFileUrl());
            return result;
        }).orElseGet(() -> {
            Map<String, Object> empty = new HashMap<>();
            empty.put("message", "Chưa có phiên bản nào");
            return empty;
        });
    }
}