package vn.quankhu.baove.registration;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import vn.quankhu.baove.audit.AuditService;
import vn.quankhu.baove.device.Device;
import vn.quankhu.baove.device.DeviceRepository;
import vn.quankhu.baove.device.PlatformType;
import vn.quankhu.baove.officer.Officer;
import vn.quankhu.baove.officer.OfficerRepository;
import vn.quankhu.baove.registration.dto.RegisterRequest;
import vn.quankhu.baove.registration.dto.RegisterResponse;
import vn.quankhu.baove.registration.dto.RegistrationListItem;
import vn.quankhu.baove.regulation.Regulation;
import vn.quankhu.baove.regulation.RegulationAcceptance;
import vn.quankhu.baove.regulation.RegulationAcceptanceRepository;
import vn.quankhu.baove.regulation.RegulationRepository;
import vn.quankhu.baove.roster.RosterEntry;
import vn.quankhu.baove.roster.RosterMatchService;
import vn.quankhu.baove.soldier.Soldier;
import vn.quankhu.baove.soldier.SoldierRepository;
import vn.quankhu.baove.unit.Unit;
import vn.quankhu.baove.unit.UnitRepository;

@Service 
public class RegistrationService {
    
    private static final Logger log = LoggerFactory.getLogger(RegistrationService.class);
    
    private final SoldierRepository soldierRepo;
    private final DeviceRepository deviceRepo;
    private final RegistrationRepository registrationRepo;
    private final UnitRepository unitRepo;
    private final OfficerRepository officerRepo;
    private final AuditService auditService;
    private final RegulationRepository regulationRepo;
    private final RegulationAcceptanceRepository acceptanceRepo;
    private final RosterMatchService rosterMatchService;

    @Value("${app.device.machine-code-secret}")
    private String machineCodeSecret;

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    public RegistrationService(SoldierRepository soldierRepo, DeviceRepository deviceRepo, RegistrationRepository registrationRepo, UnitRepository unitRepository, OfficerRepository officerRepo, AuditService auditService, RegulationRepository regulationRepo, RegulationAcceptanceRepository regulationAcceptanceRepo, RosterMatchService rosterMatchService){
        this.soldierRepo = soldierRepo;
        this.deviceRepo = deviceRepo;
        this.registrationRepo = registrationRepo;
        this.unitRepo = unitRepository;
        this.officerRepo = officerRepo;
        this.auditService = auditService;
        this.regulationRepo = regulationRepo;
        this.acceptanceRepo = regulationAcceptanceRepo;
        this.rosterMatchService = rosterMatchService;
    }

    @Transactional
    public RegisterResponse register(RegisterRequest req){
        validate(req);

        if (req.rulesVersion() == null || req.rulesVersion().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Thiếu phiên bản quy chế đã đồng ý");
        }
        Regulation activeReg = regulationRepo
                .findByVersionAndActiveTrue(req.rulesVersion().trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Phiên bản quy chế '" + req.rulesVersion() + "' không tồn tại hoặc đã ngừng hiệu lực"));

        String serviceNumber = RosterMatchService.normalizeServiceNumber(req.serviceNumber());
        LocalDate birthDate = parseBirthDate(req.birthDate());
        Soldier soldier = soldierRepo.findByServiceNumber(serviceNumber).orElse(null);

        // Đã nhập file quân số thì file là căn cứ duy nhất. Bảng soldiers chứa cả người tự khai
        // khi đăng ký nên chỉ dùng tạm khi chưa có file nào.
        boolean hasRoster = rosterMatchService.hasRoster();
        String mismatchNote;
        if (hasRoster) {
            RosterEntry entry = rosterMatchService.find(serviceNumber).orElse(null);
            mismatchNote = entry == null
                    ? RosterMatchService.notInRoster(serviceNumber)
                    : RosterMatchService.mismatchNote(entry.fullName, entry.birthDate, req.fullName(), birthDate);
        } else if (soldier == null) {
            mismatchNote = RosterMatchService.notInRoster(serviceNumber);
        } else {
            mismatchNote = RosterMatchService.mismatchNote(
                    soldier.getFullName(), soldier.getBirthDate(), req.fullName(), birthDate);
        }
        boolean rosterMatch = mismatchNote == null;

        if (soldier == null) {
            soldier = new Soldier();
            soldier.setFullName(req.fullName().trim());
            soldier.setServiceNumber(serviceNumber);
            soldier.setBirthDate(birthDate);
            soldier.setRank(req.rank());
            soldier.setPosition(req.position());
            soldier.setUnitId(req.unitId());
            soldier.setPhone(req.phone());
            soldier = soldierRepo.save(soldier);
        }
        if (hasRoster && rosterMatch) {
            rosterMatchService.syncSoldier(soldier.getId());
        }

        String machineCode = UUID.randomUUID().toString();
        String qrSignature = hmacSha256(machineCode);


        Device device = new Device();
        device.setSoldierId(soldier.getId());
        device.setPlatform(PlatformType.ANDROID);
        device.setBrand(req.deviceBrand());
        device.setModel(req.deviceModel());
        device.setAndroidVersion(req.androidVersion());
        device.setAndroidId(req.androidId());
        device.setImei(req.imei());
        device.setAppVersion(req.appVersion());
        device.setMachineCode(machineCode);
        device.setQrSignature(qrSignature);
        device.setQrSignatureIssuedAt(Instant.now());
        device = deviceRepo.save(device);

        String photoUrl = null;
        if(req.photoBase64() != null && !req.photoBase64().isBlank())
            photoUrl = savePhoto(req.photoBase64());

        Registration reg = new Registration();
        reg.setSoldierId(soldier.getId());
        reg.setDeviceId(device.getId());
        reg.setPhotoUrl(photoUrl);
        reg.setRosterMatch(rosterMatch);
        reg.setRosterMismatchNote(mismatchNote);
        reg.setDeclaredFullName(req.fullName().trim());
        reg.setDeclaredBirthDate(birthDate);
        reg.setStatus(rosterMatch ? RegistrationStatus.PENDING : RegistrationStatus.ROSTER_MISMATCH);
        reg = registrationRepo.save(reg);

        if (!acceptanceRepo.existsBySoldierIdAndRegulationId(soldier.getId(), activeReg.getId())) {
            RegulationAcceptance acc = new RegulationAcceptance();
            acc.setSoldierId(soldier.getId());
            acc.setRegulationId(activeReg.getId());
            acceptanceRepo.save(acc);
            log.info("[REGULATION ACCEPT] soldier={} regulation={} version={}",
                    soldier.getId(), activeReg.getId(), activeReg.getVersion());
        }

        log.info("[REGISTER] id={} user={} status={} rosterMatch={}", reg.getId(), req.fullName(), reg.getStatus(), rosterMatch);
        return new RegisterResponse(
                reg.getId(),
                reg.getStatus().name(),
                rosterMatch,
                machineCode,
                qrSignature,
                photoUrl,
                rosterMatch
                    ? "Đăng ký thành công, chờ cán bộ đại đội duyệt"
                    : "Đăng ký đã ghi nhận nhưng không khớp quân số. Cán bộ sẽ kiểm tra."
        );
    }

    public RegisterResponse checkStatus(String machineCode) {
        Device d = deviceRepo.findByMachineCode(machineCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Machine code không tồn tại"));

        Registration found = registrationRepo.findByDeviceId(d.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Chưa có đăng ký"));

        return new RegisterResponse(
                found.getId(),
                found.getStatus().name(),
                found.isRosterMatch(),
                d.getMachineCode(),
                d.getQrSignature(),
                found.getPhotoUrl(),
                switch (found.getStatus()) {
                    case PENDING -> "Đang chờ duyệt";
                    case APPROVED -> "Đã được duyệt";
                    case REJECTED -> "Bị từ chối: " + (found.getRejectReason() == null ? "" : found.getRejectReason());
                    case ROSTER_MISMATCH -> "Chờ cán bộ xác minh quân số";
                }
        );
    }

    public List<RegistrationListItem> listForOfficer(Long officerId, String statusFilter){
        Officer officer = officerRepo.findById(officerId).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Officer không tồn tại"));

        Set<Long> allowedUnitIds = resolveAllowedUnits(officer);

        List<Registration> regs;
        if(statusFilter == null || statusFilter.isBlank())
            regs = registrationRepo.findTop100ByOrderByCreatedAtDesc();
        else {
            RegistrationStatus status = RegistrationStatus.valueOf(statusFilter.toUpperCase());
            regs = registrationRepo.findByStatusOrderByCreatedAtDesc(status);
        }

        List<RegistrationListItem> result = new ArrayList<>();
        for(Registration r : regs) {
            Soldier s = soldierRepo.findById(r.getSoldierId()).orElse(null);
            if(s == null) continue;
            if(!allowedUnitIds.contains(s.getUnitId())) continue;

            Unit u = unitRepo.findById(s.getUnitId()).orElse(null);
            Device d = deviceRepo.findById(r.getDeviceId()).orElse(null);

            result.add(new RegistrationListItem(r.getId(), s.getFullName(), s.getServiceNumber(), u != null ? u.getName() : "", d != null ? (d.getBrand() + " " + d.getModel()) : "", r.getStatus().name(), r.isRosterMatch(), r.getCreatedAt(), r.getPhotoUrl()));
        }
        return result;
    }

    @Transactional
    public RegistrationListItem approve(Long regId, Long officerId){
        Registration r = registrationRepo.findById(regId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration không tồn tại"));
        if(r.getStatus() == RegistrationStatus.APPROVED)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Đã được duyệt rồi");
        r.setStatus(RegistrationStatus.APPROVED);
        r.setApprovedBy(officerId);
        r.setApprovedAt(Instant.now());
        r.setRejectReason(null);
        registrationRepo.save(r);
        log.info("[APPROVE] reg={} by officer={}", regId, officerId);
        auditService.log(officerId, "REGISTRATION_APPROVE", "registration", regId, null);
        return toListItem(r);
    }

    @Transactional
    public RegistrationListItem reject(Long regId, Long officerId, String reason){
        Registration r = registrationRepo.findById(regId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration không tồn tại"));
        r.setStatus(RegistrationStatus.REJECTED);
        r.setApprovedBy(officerId);
        r.setApprovedAt(Instant.now());
        r.setRejectReason(reason == null || reason.isBlank() ? "Không có lý do cụ thể" : reason);
        registrationRepo.save(r);
        log.info("[REJECT] reg={} by officer={} reason={}", regId, officerId, reason);
        auditService.log(officerId, "REGISTRATION_REJECT", "registration", regId, "{\"reason\":\"" + esc(reason) + "\"}");
        return toListItem(r);
    }

    private RegistrationListItem toListItem(Registration r) {
        Soldier s = soldierRepo.findById(r.getSoldierId()).orElse(null);
        Unit u = s != null ? unitRepo.findById(s.getUnitId()).orElse(null) : null;
        Device d = deviceRepo.findById(r.getDeviceId()).orElse(null);
        return new RegistrationListItem(r.getId(), s != null ? s.getFullName() : "", s != null ? s.getServiceNumber() : "", u != null ? u.getName() : "", d != null ? (d.getBrand() + " " + d.getModel()) : "", r.getStatus().name(), r.isRosterMatch(), r.getCreatedAt(), r.getPhotoUrl());
    }

    private Set<Long> resolveAllowedUnits(Officer officer) {
        if(officer.getUnitId() == null)
            return new HashSet<>(unitRepo.findAll().stream().map(Unit::getId).toList());
        Unit base = unitRepo.findById(officer.getUnitId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Unit không tồn tại"));
        String prefix = base.getPath();
        Set<Long> ids = new HashSet<>();
        for(Unit u : unitRepo.findByActiveTrueOrderByPathAsc())
            if(u.getPath() != null && (u.getPath().equals(prefix) || u.getPath().startsWith(prefix + ".")))
                ids.add(u.getId());
        return ids;
    }
    
    private void validate(RegisterRequest req) {
        if (req.fullName() == null || req.fullName().isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu họ tên");
        if (req.fullName().trim().length() > 255)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Họ tên quá dài");
        if (req.serviceNumber() == null || req.serviceNumber().isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu số hiệu");
        if (req.unitId() == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu đơn vị");
        if (req.deviceModel() == null || req.deviceModel().isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu model máy");
    }

    private String savePhoto(String photoBase64) {
        try {
            String raw = photoBase64;
            int comma = photoBase64.indexOf(',');
            if(comma >= 0) raw = photoBase64.substring(comma + 1);

            byte[] bytes = Base64.getDecoder().decode(raw);
            if(bytes.length > 5 * 1024 * 1024)
                throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Ảnh quá 5MB");

            Path dir = Paths.get(uploadDir, "photos");
            Files.createDirectories(dir);
            String fileName = UUID.randomUUID() + ".jpg";
            Files.write(dir.resolve(fileName), bytes);
            return "/uploads/photos/" + fileName;
        } catch (ResponseStatusException e){
            throw e;
        } catch (Exception e){
            log.warn("Không lưu được ảnh: {}", e.getMessage());
            return null;
        }
    }

    private String hmacSha256(String input) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(machineCodeSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] sig = mac.doFinal(input.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(sig);
        } catch (Exception e) {
            throw new RuntimeException("Không thể tạo chữ ký QR", e);
        }
    }

    public RegistrationListItem getById(Long officerId, Long regId) {
        Officer officer = officerRepo.findById(officerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Officer không tồn tại"));
        Set<Long> allowedUnitIds = resolveAllowedUnits(officer);
        Registration r = registrationRepo.findById(regId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đăng ký"));
        Soldier s = soldierRepo.findById(r.getSoldierId()).orElse(null);
        if (s == null || !allowedUnitIds.contains(s.getUnitId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Không có quyền xem đăng ký này");
        }
        return toListItem(r);
    }

    public static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ");
    }

    private static final List<DateTimeFormatter> BIRTH_FORMATS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE,  // yyyy-MM-dd
            DateTimeFormatter.ofPattern("d/M/yyyy"),
            DateTimeFormatter.ofPattern("yyyy/M/d"),
            DateTimeFormatter.ofPattern("d-M-yyyy"));

    /** @return null nếu bỏ trống hoặc không đọc được */
    private static LocalDate parseBirthDate(String s) {
        if (s == null || s.isBlank()) return null;
        for (DateTimeFormatter f : BIRTH_FORMATS) {
            try {
                return LocalDate.parse(s.trim(), f);
            } catch (DateTimeParseException ignored) {
                // thử định dạng tiếp theo
            }
        }
        return null;
    }
}
