package vn.quankhu.baove.appversion;

import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class AppVersionController {
    private final AppVersionService service;
    private final AppVersionRepository repo;

    public AppVersionController(AppVersionService service, AppVersionRepository repo) {
        this.service = service;
        this.repo = repo;
    }

    // Public: App kiểm tra cập nhật
    @GetMapping("/public/app-version/latest")
    public Map<String, Object> latest() {
        return service.getLatestVersion();
    }

    // Public: Tải file APK
    @GetMapping("/public/app-version/download/{filename}")
    public ResponseEntity<Resource> download(@PathVariable String filename) throws Exception {
        Path file = Paths.get("./apks").resolve(filename).normalize();
        Resource resource = new UrlResource(file.toUri());
        if (resource.exists() && resource.isReadable()) {
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                    .body(resource);
        }
        throw new Exception("File not found");
    }

    // Admin (QT): Upload phiên bản mới
    @PostMapping("/admin/app-versions")
    public Map<String, Object> upload(
            @RequestParam("versionCode") Integer versionCode,
            @RequestParam("versionName") String versionName,
            @RequestParam(value = "releaseNote", required = false) String releaseNote,
            @RequestParam(value = "mandatory", defaultValue = "false") Boolean mandatory,
            @RequestParam("file") MultipartFile file,
            Authentication auth
    ) {
        Long officerId = Long.parseLong(auth.getName());
        AppVersion v = service.uploadVersion(versionCode, versionName, releaseNote, mandatory, officerId, file);

        Map<String, Object> result = new HashMap<>();
        result.put("id", v.getId());
        result.put("versionCode", v.getVersionCode());
        result.put("url", v.getFileUrl());
        return result;
    }

    @GetMapping("/admin/app-versions")
    public List<AppVersion> listAll() {
        return repo.findAllByOrderByVersionCodeDesc();
    }
}