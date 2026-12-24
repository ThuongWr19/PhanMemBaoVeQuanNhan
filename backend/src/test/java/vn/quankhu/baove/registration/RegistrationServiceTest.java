package vn.quankhu.baove.registration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import vn.quankhu.baove.audit.AuditService;
import vn.quankhu.baove.device.Device;
import vn.quankhu.baove.device.DeviceRepository;
import vn.quankhu.baove.officer.OfficerRepository;
import vn.quankhu.baove.registration.dto.RegisterRequest;
import vn.quankhu.baove.registration.dto.RegisterResponse;
import vn.quankhu.baove.regulation.Regulation;
import vn.quankhu.baove.regulation.RegulationAcceptanceRepository;
import vn.quankhu.baove.regulation.RegulationRepository;
import vn.quankhu.baove.roster.RosterEntry;
import vn.quankhu.baove.roster.RosterEntryRepository;
import vn.quankhu.baove.roster.RosterMatchService;
import vn.quankhu.baove.soldier.Soldier;
import vn.quankhu.baove.soldier.SoldierRepository;
import vn.quankhu.baove.unit.Unit;
import vn.quankhu.baove.unit.UnitRepository;
import org.mockito.quality.Strictness;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("RegistrationService Unit Tests")
class RegistrationServiceTest {

    @Mock private SoldierRepository soldierRepo;
    @Mock private DeviceRepository deviceRepo;
    @Mock private RegistrationRepository registrationRepo;
    @Mock private UnitRepository unitRepo;
    @Mock private OfficerRepository officerRepo;
    @Mock private AuditService auditService;
    @Mock private RegulationRepository regulationRepo;
    @Mock private RegulationAcceptanceRepository acceptanceRepo;

    @Mock private RosterEntryRepository rosterRepo;
    @Mock private JdbcTemplate jdbc;

    private RegistrationService service;

    private Unit unit;

    @BeforeEach
    void setUp() {
        unit = new Unit() {
            @Override public Long getId() { return 4L; }
            @Override public String getName() { return "Đại đội 1"; }
            @Override public String getPath() { return "1.1.1.1"; }
            
        };
        service = new RegistrationService(soldierRepo, deviceRepo, registrationRepo, unitRepo, officerRepo,
                auditService, regulationRepo, acceptanceRepo, new RosterMatchService(rosterRepo, jdbc));
        ReflectionTestUtils.setField(service, "machineCodeSecret", "test-secret-key");
    }

    @Nested
    @DisplayName("register()")
    class RegisterTests {

        @Test
        @DisplayName("Đăng ký thành công khi khớp quân số")
        void shouldRegisterSuccessfullyWithRosterMatch() {
            // Arrange
            Soldier existingSoldier = new Soldier();
            existingSoldier.setId(1L);
            existingSoldier.setFullName("Nguyễn Văn An");
            existingSoldier.setServiceNumber("QN001");
            existingSoldier.setBirthDate(java.time.LocalDate.of(2000, 1, 15));
            existingSoldier.setUnitId(4L);

            RegisterRequest req = new RegisterRequest(
                    "Nguyễn Văn An", "QN001", "2000-01-15",
                    "Binh nhất", "Chiến sĩ", 4L, "0901111111",
                    "Samsung", "Galaxy A54", "14", "android123", "123456789012345",
                    "1.0.0", null, "v1.0"
            );

            when(soldierRepo.findByServiceNumber("QN001")).thenReturn(Optional.of(existingSoldier));
            when(regulationRepo.findByVersionAndActiveTrue("v1.0"))
                    .thenReturn(Optional.of(new Regulation() {
                        @Override public Long getId() { return 1L; }
                        @Override public String getVersion() { return "v1.0"; }
                    }));
            when(deviceRepo.save(any(Device.class))).thenAnswer(inv -> {
                Device d = inv.getArgument(0);
                d.setId(10L);
                d.setMachineCode("test-machine-code");
                d.setQrSignature("test-signature");
                return d;
            });
            when(registrationRepo.save(any(Registration.class))).thenAnswer(inv -> {
                Registration r = inv.getArgument(0);
                r.setId(100L);
                return r;
            });
            when(acceptanceRepo.existsBySoldierIdAndRegulationId(1L, 1L)).thenReturn(false);

            // Act
            RegisterResponse result = service.register(req);

            // Assert
            assertThat(result.status()).isEqualTo("PENDING");
            assertThat(result.rosterMatch()).isTrue();
            assertThat(result.machineCode()).isNotNull();
            assertThat(result.qrSignature()).isNotNull();

            verify(deviceRepo).save(any(Device.class));
            verify(registrationRepo).save(any(Registration.class));
            verify(acceptanceRepo).save(any());
        }

        @Test
        @DisplayName("Đăng ký với trạng thái ROSTER_MISMATCH khi không khớp họ tên")
        void shouldRegisterWithMismatchWhenNameDiffers() {
            // Arrange
            Soldier existingSoldier = new Soldier();
            existingSoldier.setId(1L);
            existingSoldier.setFullName("Trần Văn B"); // Khác họ tên
            existingSoldier.setServiceNumber("QN001");
            existingSoldier.setBirthDate(java.time.LocalDate.of(2000, 1, 15));

            RegisterRequest req = new RegisterRequest(
                    "Nguyễn Văn A", "QN001", "2000-01-15",
                    null, null, 4L, null,
                    "Samsung", "A54", "14", "android123", "123456789012345",
                    "1.0.0", null, "v1.0"
            );

            when(soldierRepo.findByServiceNumber("QN001")).thenReturn(Optional.of(existingSoldier));
            when(regulationRepo.findByVersionAndActiveTrue("v1.0"))
                    .thenReturn(Optional.of(new Regulation() {
                        @Override public Long getId() { return 1L; }
                        @Override public String getVersion() { return "v1.0"; }
                    }));
            when(deviceRepo.save(any())).thenAnswer(inv -> {
                Device d = inv.getArgument(0);
                d.setId(10L);
                d.setMachineCode("mc");
                d.setQrSignature("sig");
                return d;
            });
            when(registrationRepo.save(any())).thenAnswer(inv -> {
                Registration r = inv.getArgument(0);
                r.setId(100L);
                return r;
            });

            // Act
            RegisterResponse result = service.register(req);

            // Assert
            assertThat(result.status()).isEqualTo("ROSTER_MISMATCH");
            assertThat(result.rosterMatch()).isFalse();
            assertThat(result.message()).contains("không khớp");
        }

        @Test
        @DisplayName("Tạo soldier mới khi số hiệu chưa có trong quân số")
        void shouldCreateNewSoldierWhenServiceNumberNotFound() {
            // Arrange
            RegisterRequest req = new RegisterRequest(
                    "Người Mới", "QN999", "2000-01-01",
                    null, null, 4L, null,
                    "Samsung", "A54", "14", "android123", "123456789012345",
                    "1.0.0", null, "v1.0"
            );

            when(soldierRepo.findByServiceNumber("QN999")).thenReturn(Optional.empty());
            when(regulationRepo.findByVersionAndActiveTrue("v1.0"))
                    .thenReturn(Optional.of(new Regulation() {
                        @Override public Long getId() { return 1L; }
                        @Override public String getVersion() { return "v1.0"; }
                    }));
            when(soldierRepo.save(any(Soldier.class))).thenAnswer(inv -> {
                Soldier s = inv.getArgument(0);
                s.setId(99L);
                return s;
            });
            when(deviceRepo.save(any())).thenAnswer(inv -> {
                Device d = inv.getArgument(0);
                d.setId(10L);
                d.setMachineCode("mc");
                d.setQrSignature("sig");
                return d;
            });
            when(registrationRepo.save(any())).thenAnswer(inv -> {
                Registration r = inv.getArgument(0);
                r.setId(100L);
                return r;
            });

            // Act
            RegisterResponse result = service.register(req);

            // Assert
            verify(soldierRepo).save(any(Soldier.class));
            assertThat(result.status()).isEqualTo("ROSTER_MISMATCH");
        }

        @Test
        @DisplayName("Ném 400 khi thiếu họ tên")
        void shouldThrow400WhenFullNameMissing() {
            // Arrange
            RegisterRequest req = new RegisterRequest(
                    "", "QN001", "2000-01-15",
                    null, null, 4L, null,
                    "Samsung", "A54", "14", "android123", "123456789012345",
                    "1.0.0", null, "v1.0"
            );

            // Act & Assert
            assertThatThrownBy(() -> service.register(req))
                    .isInstanceOf(ResponseStatusException.class)
                    .satisfies(ex -> {
                        ResponseStatusException rse = (ResponseStatusException) ex;
                        assertThat(rse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    });
        }

        @Test
        @DisplayName("Ném 400 khi thiếu phiên bản quy chế")
        void shouldThrow400WhenRulesVersionMissing() {
            // Arrange
            RegisterRequest req = new RegisterRequest(
                    "A", "QN001", "2000-01-15",
                    null, null, 4L, null,
                    "Samsung", "A54", "14", "android123", "123456789012345",
                    "1.0.0", null, null
            );

            // Act & Assert
            assertThatThrownBy(() -> service.register(req))
                    .isInstanceOf(ResponseStatusException.class)
                    .satisfies(ex -> {
                        ResponseStatusException rse = (ResponseStatusException) ex;
                        assertThat(rse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                        assertThat(rse.getReason()).contains("phiên bản quy chế");
                    });
        }

        @Test
        @DisplayName("Ném 400 khi phiên bản quy chế không tồn tại")
        void shouldThrow400WhenRulesVersionNotFound() {
            // Arrange
            RegisterRequest req = new RegisterRequest(
                    "A", "QN001", "2000-01-15",
                    null, null, 4L, null,
                    "Samsung", "A54", "14", "android123", "123456789012345",
                    "1.0.0", null, "v9.9"
            );
            when(regulationRepo.findByVersionAndActiveTrue("v9.9")).thenReturn(Optional.empty());

            // Act & Assert
            assertThatThrownBy(() -> service.register(req))
                    .isInstanceOf(ResponseStatusException.class)
                    .satisfies(ex -> {
                        ResponseStatusException rse = (ResponseStatusException) ex;
                        assertThat(rse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    });
        }
    }

    @Nested
    @DisplayName("register() khi đã nhập quân số Excel")
    class RosterTests {

        @BeforeEach
        void setUpRoster() {
            RosterEntry e = new RosterEntry();
            e.serviceNumber = "QN500";
            e.fullName = "Lê Văn Cường";
            e.birthDate = java.time.LocalDate.of(2001, 2, 3);
            e.unitId = 5L;
            when(rosterRepo.countByActiveTrue()).thenReturn(1L);
            when(rosterRepo.findByServiceNumberAndActiveTrue("QN500")).thenReturn(Optional.of(e));
            when(regulationRepo.findByVersionAndActiveTrue("v1.0")).thenReturn(Optional.of(new Regulation()));
            when(soldierRepo.save(any())).thenAnswer(inv -> {
                Soldier s = inv.getArgument(0);
                s.setId(99L);
                return s;
            });
            when(deviceRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
            when(registrationRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        }

        private RegisterRequest req(String name, String number, String birth) {
            return new RegisterRequest(name, number, birth, null, null, 4L, null,
                    "Samsung", "A54", "14", "a", "123456789012345", "1.0.0", null, "v1.0");
        }

        @Test
        @DisplayName("Có trong file Excel, chưa từng đăng ký: khớp và lấy thông tin theo quân số")
        void matchesNewSoldierFromRoster() {
            RegisterResponse r = service.register(req("Lê Văn Cường", " qn500 ", "2001-02-03"));

            assertThat(r.status()).isEqualTo("PENDING");
            assertThat(r.rosterMatch()).isTrue();
            verify(jdbc).update(contains("UPDATE soldiers"), eq(99L));

            ArgumentCaptor<Registration> saved = ArgumentCaptor.forClass(Registration.class);
            verify(registrationRepo).save(saved.capture());
            assertThat(saved.getValue().getDeclaredFullName()).isEqualTo("Lê Văn Cường");
            assertThat(saved.getValue().getDeclaredBirthDate()).isEqualTo("2001-02-03");
        }

        @Test
        @DisplayName("Sai ngày sinh: không khớp, không ghi đè thông tin, không lộ quân số cho người đăng ký")
        void mismatchDoesNotLeakRoster() {
            RegisterResponse r = service.register(req("Lê Văn Cường", "QN500", "1999-09-09"));

            assertThat(r.status()).isEqualTo("ROSTER_MISMATCH");
            assertThat(r.message()).doesNotContain("2001");
            verifyNoInteractions(jdbc);
        }

        @Test
        @DisplayName("Từng tự khai trước đó nhưng không có trong file: vẫn không khớp")
        void selfDeclaredSoldierIsNotRoster() {
            Soldier s = new Soldier();
            s.setId(7L);
            s.setServiceNumber("QN777");
            s.setFullName("Người Lạ");
            when(soldierRepo.findByServiceNumber("QN777")).thenReturn(Optional.of(s));

            assertThat(service.register(req("Người Lạ", "QN777", "2000-01-01")).rosterMatch()).isFalse();
        }
    }

    @Nested
    @DisplayName("approve() và reject()")
    class ApproveRejectTests {

        @Test
        @DisplayName("Duyệt đăng ký thành công")
        void shouldApproveSuccessfully() {
            // Arrange
            Registration reg = new Registration();
            reg.setId(100L);
            reg.setSoldierId(1L);
            reg.setDeviceId(10L);
            reg.setStatus(RegistrationStatus.PENDING);

            when(registrationRepo.findById(100L)).thenReturn(Optional.of(reg));

            // Act
            service.approve(100L, 20L);

            // Assert
            ArgumentCaptor<Registration> captor = ArgumentCaptor.forClass(Registration.class);
            verify(registrationRepo).save(captor.capture());

            Registration saved = captor.getValue();
            assertThat(saved.getStatus()).isEqualTo(RegistrationStatus.APPROVED);
            assertThat(saved.getApprovedBy()).isEqualTo(20L);
            assertThat(saved.getApprovedAt()).isNotNull();
            assertThat(saved.getRejectReason()).isNull();

            verify(auditService).log(20L, "REGISTRATION_APPROVE", "registration", 100L, null);
        }

        @Test
        @DisplayName("Ném 400 khi duyệt lại registration đã duyệt")
        void shouldThrow400WhenApprovingAlreadyApproved() {
            // Arrange
            Registration reg = new Registration();
            reg.setId(100L);
            reg.setStatus(RegistrationStatus.APPROVED);
            when(registrationRepo.findById(100L)).thenReturn(Optional.of(reg));

            // Act & Assert
            assertThatThrownBy(() -> service.approve(100L, 20L))
                    .isInstanceOf(ResponseStatusException.class)
                    .satisfies(ex -> {
                        ResponseStatusException rse = (ResponseStatusException) ex;
                        assertThat(rse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    });
        }

        @Test
        @DisplayName("Từ chối đăng ký với lý do")
        void shouldRejectWithReason() {
            // Arrange
            Registration reg = new Registration();
            reg.setId(100L);
            reg.setSoldierId(1L);
            reg.setDeviceId(10L);
            reg.setStatus(RegistrationStatus.PENDING);

            when(registrationRepo.findById(100L)).thenReturn(Optional.of(reg));
            when(soldierRepo.findById(1L)).thenReturn(Optional.empty());
            when(unitRepo.findById(any())).thenReturn(Optional.empty());
            when(deviceRepo.findById(10L)).thenReturn(Optional.empty());

            // Act
            service.reject(100L, 20L, "Thông tin sai");

            // Assert
            ArgumentCaptor<Registration> captor = ArgumentCaptor.forClass(Registration.class);
            verify(registrationRepo).save(captor.capture());

            Registration saved = captor.getValue();
            assertThat(saved.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
            assertThat(saved.getRejectReason()).isEqualTo("Thông tin sai");

            verify(auditService).log(eq(20L), eq("REGISTRATION_REJECT"),
                    eq("registration"), eq(100L), contains("Thông tin sai"));
        }
    }
}