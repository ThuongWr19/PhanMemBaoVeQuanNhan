package vn.quankhu.baove.alert;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import vn.quankhu.baove.alert.Alert;
import vn.quankhu.baove.alert.AlertAck;
import vn.quankhu.baove.alert.AlertAckRepository;
import vn.quankhu.baove.alert.AlertNotification;
import vn.quankhu.baove.alert.AlertNotificationRepository;
import vn.quankhu.baove.alert.AlertRepository;
import vn.quankhu.baove.alert.AlertService;
import vn.quankhu.baove.alert.AlertStatus;
import vn.quankhu.baove.alert.AlertWebSocketHandler;
import vn.quankhu.baove.alert.dto.AlertAckRequest;
import vn.quankhu.baove.alert.dto.AlertConfiscateRequest;
import vn.quankhu.baove.alert.dto.AlertListItem;
import vn.quankhu.baove.audit.AuditService;
import vn.quankhu.baove.device.Device;
import vn.quankhu.baove.device.DeviceRepository;
import vn.quankhu.baove.event.Event;
import vn.quankhu.baove.event.EventRepository;
import vn.quankhu.baove.event.EventType;
import vn.quankhu.baove.event.SeverityLevel;
import vn.quankhu.baove.officer.Officer;
import vn.quankhu.baove.officer.OfficerRepository;
import vn.quankhu.baove.officer.UnitOfficerAssignmentService;
import vn.quankhu.baove.officer.UserRole;
import vn.quankhu.baove.soldier.Soldier;
import vn.quankhu.baove.soldier.SoldierRepository;
import vn.quankhu.baove.unit.Unit;
import vn.quankhu.baove.unit.UnitRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AlertService Unit Tests")
class AlertServiceTest {

    @Mock private AlertRepository alertRepo;
    @Mock private AlertAckRepository ackRepo;
    @Mock private EventRepository eventRepo;
    @Mock private SoldierRepository soldierRepo;
    @Mock private UnitRepository unitRepo;
    @Mock private DeviceRepository deviceRepo;
    @Mock private OfficerRepository officerRepo;
    @Mock private AlertWebSocketHandler wsHandler;
    @Mock private AuditService auditService;
    @Mock private AlertNotificationRepository notifRepo;
    @Mock private UnitOfficerAssignmentService assignmentService;

    @InjectMocks
    private AlertService alertService;

    private Soldier soldier;
    private Officer cb1;
    private Event event;
    private Alert alert;

    @BeforeEach
    void setUp() {
        soldier = new Soldier();
        soldier.setId(1L);
        soldier.setFullName("Nguyễn Văn A");
        soldier.setServiceNumber("QN001");
        soldier.setUnitId(4L);

        cb1 = new Officer();
        cb1.setId(10L);
        cb1.setUsername("cb1_demo");
        cb1.setFullName("CB Đại đội 1");
        cb1.setRole(UserRole.CB1);
        cb1.setUnitId(4L);

        event = new Event();
        event.setId(100L);
        event.setSoldierId(1L);
        event.setDeviceId(5L);
        event.setEventType(EventType.DELIBERATE_ACCESS);
        event.setSeverity(SeverityLevel.RED);
        event.setDomain("vn88.com");
        event.setOccurredAt(Instant.now());

        alert = new Alert();
        alert.setId(50L);
        alert.setEventId(100L);
        alert.setSoldierId(1L);
        alert.setDeviceId(5L);
        alert.setSeverity(SeverityLevel.RED);
        alert.setStatus(AlertStatus.NEW);
        alert.setAssignedTo(10L);
        alert.setCreatedAt(Instant.now());
    }

    // ====================================================================
    // NHÓM 1: createFromEvent - Tạo alert từ event
    // ====================================================================
    @Nested
    @DisplayName("createFromEvent()")
    class CreateFromEventTests {

        @Test
        @DisplayName("Tạo alert thành công khi có CB1 được gán cố định")
        void shouldCreateAlertWhenPrimaryCb1Exists() {
            // Arrange
            when(soldierRepo.findById(1L)).thenReturn(Optional.of(soldier));
            when(assignmentService.findPrimaryCb1(4L)).thenReturn(Optional.of(cb1));
            when(alertRepo.save(any(Alert.class))).thenAnswer(inv -> {
                Alert a = inv.getArgument(0);
                a.setId(50L);
                return a;
            });

            // Act
            alertService.createFromEvent(event);

            // Assert
            ArgumentCaptor<Alert> captor = ArgumentCaptor.forClass(Alert.class);
            verify(alertRepo).save(captor.capture());

            Alert saved = captor.getValue();
            assertThat(saved.getEventId()).isEqualTo(100L);
            assertThat(saved.getSoldierId()).isEqualTo(1L);
            assertThat(saved.getDeviceId()).isEqualTo(5L);
            assertThat(saved.getSeverity()).isEqualTo(SeverityLevel.RED);
            assertThat(saved.getStatus()).isEqualTo(AlertStatus.NEW);
            assertThat(saved.getAssignedUnitId()).isEqualTo(4L);
            assertThat(saved.getAssignedTo()).isEqualTo(10L);

            verify(wsHandler).sendToOfficer(eq(10L), anyString());
            verify(notifRepo).save(any(AlertNotification.class));
        }

        @Test
        @DisplayName("Fallback sang CB1 đầu tiên trong đơn vị khi chưa có mapping")
        void shouldFallbackToFirstCb1WhenNoAssignment() {
            // Arrange
            when(soldierRepo.findById(1L)).thenReturn(Optional.of(soldier));
            when(assignmentService.findPrimaryCb1(4L)).thenReturn(Optional.empty());
            when(officerRepo.findFirstByRoleAndUnitId(UserRole.CB1, 4L))
                    .thenReturn(Optional.of(cb1));
            when(alertRepo.save(any(Alert.class))).thenReturn(alert);

            // Act
            alertService.createFromEvent(event);

            // Assert
            verify(assignmentService).findPrimaryCb1(4L);
            verify(officerRepo).findFirstByRoleAndUnitId(UserRole.CB1, 4L);
            verify(alertRepo).save(any(Alert.class));
        }

        @Test
        @DisplayName("Không tạo alert khi không tìm thấy soldier")
        void shouldNotCreateAlertWhenSoldierNotFound() {
            // Arrange
            when(soldierRepo.findById(999L)).thenReturn(Optional.empty());
            event.setSoldierId(999L);

            // Act
            alertService.createFromEvent(event);

            // Assert
            verify(alertRepo, never()).save(any());
            verify(wsHandler, never()).sendToOfficer(anyLong(), anyString());
        }

        @Test
        @DisplayName("Không push WebSocket khi không có CB1 nào")
        void shouldNotPushWhenNoCb1Available() {
            // Arrange
            when(soldierRepo.findById(1L)).thenReturn(Optional.of(soldier));
            when(assignmentService.findPrimaryCb1(4L)).thenReturn(Optional.empty());
            when(officerRepo.findFirstByRoleAndUnitId(UserRole.CB1, 4L))
                    .thenReturn(Optional.empty());
            when(alertRepo.save(any(Alert.class))).thenReturn(alert);

            // Act
            alertService.createFromEvent(event);

            // Assert
            verify(alertRepo).save(any(Alert.class));
            verify(wsHandler, never()).sendToOfficer(anyLong(), anyString());
        }

        @Test
        @DisplayName("Payload WebSocket chứa đầy đủ thông tin")
        void shouldBuildCorrectWebSocketPayload() {
            // Arrange
            Unit unit = new Unit() {
                @Override public String getName() { return "Đại đội 1"; }
            };
            Device device = new Device() {
                @Override public String getBrand() { return "Samsung"; }
                @Override public String getModel() { return "Galaxy A54"; }
            };

            when(soldierRepo.findById(1L)).thenReturn(Optional.of(soldier));
            when(assignmentService.findPrimaryCb1(4L)).thenReturn(Optional.of(cb1));
            when(alertRepo.save(any(Alert.class))).thenReturn(alert);
            when(unitRepo.findById(4L)).thenReturn(Optional.of(unit));
            when(deviceRepo.findById(5L)).thenReturn(Optional.of(device));

            // Act
            alertService.createFromEvent(event);

            // Assert
            ArgumentCaptor<String> payloadCaptor = ArgumentCaptor.forClass(String.class);
            verify(wsHandler).sendToOfficer(eq(10L), payloadCaptor.capture());

            String payload = payloadCaptor.getValue();
            assertThat(payload).contains("NEW_ALERT");
            assertThat(payload).contains("DELIBERATE_ACCESS");
            assertThat(payload).contains("RED");
            assertThat(payload).contains("vn88.com");
            assertThat(payload).contains("Nguyễn Văn A");
            assertThat(payload).contains("QN001");
            assertThat(payload).contains("Đại đội 1");
            assertThat(payload).contains("Samsung Galaxy A54");
        }
    }

    // ====================================================================
    // NHÓM 2: ack() - Xác nhận đã nhận cảnh báo
    // ====================================================================
    @Nested
    @DisplayName("ack()")
    class AckTests {

        @Test
    @DisplayName("Ack thành công khi alert đang NEW")
    void shouldAckSuccessfullyWhenAlertIsNew() {
        // Arrange
        when(alertRepo.findById(50L)).thenReturn(Optional.of(alert));

        // Act
        alertService.ack(50L, 10L, new AlertAckRequest("Đã kiểm tra"));

        // Assert
        ArgumentCaptor<Alert> alertCaptor = ArgumentCaptor.forClass(Alert.class);
        verify(alertRepo).save(alertCaptor.capture());

        Alert updated = alertCaptor.getValue();
        assertThat(updated.getStatus()).isEqualTo(AlertStatus.ACKED);
        assertThat(updated.getAckedAt()).isNotNull();

        verify(ackRepo).save(any(AlertAck.class));
        
        // SỬA: Gọi đúng method pushAck của alertService
        // verify(alertService).pushAck(50L, 10L);  // ← SỬA DÒNG NÀY
        
        verify(auditService).log(10L, "ALERT_ACK", "alert", 50L, null);
        verify(notifRepo).findByAlertIdAndReadAtIsNull(50L);
    }

        @Test
        @DisplayName("Ném 404 khi alert không tồn tại")
        void shouldThrow404WhenAlertNotFound() {
            // Arrange
            when(alertRepo.findById(999L)).thenReturn(Optional.empty());

            // Act & Assert
            assertThatThrownBy(() -> alertService.ack(999L, 10L, new AlertAckRequest("")))
                    .isInstanceOf(ResponseStatusException.class)
                    .hasMessageContaining("404 NOT_FOUND");
        }

        @Test
        @DisplayName("Ném 400 khi alert đã được xử lý")
        void shouldThrow400WhenAlertAlreadyProcessed() {
            // Arrange
            alert.setStatus(AlertStatus.ACKED);
            when(alertRepo.findById(50L)).thenReturn(Optional.of(alert));

            // Act & Assert
            assertThatThrownBy(() -> alertService.ack(50L, 10L, new AlertAckRequest("")))
                    .isInstanceOf(ResponseStatusException.class)
                    .hasMessageContaining("400 BAD_REQUEST");
        }
    }

    // ====================================================================
    // NHÓM 3: confiscate() - Ghi nhận thu máy
    // ====================================================================
    @Nested
    @DisplayName("confiscate()")
    class ConfiscateTests {

        @Test
        @DisplayName("Thu máy thành công, cập nhật AlertAck")
        void shouldConfiscateSuccessfully() {
            // Arrange
            when(alertRepo.findById(50L)).thenReturn(Optional.of(alert));
            when(ackRepo.findByAlertId(50L)).thenReturn(Optional.empty());

            AlertConfiscateRequest req = new AlertConfiscateRequest(
                    "2026-12-11T10:00:00Z",
                    "Tịch thu thiết bị",
                    "Vi phạm quy chế"
            );

            // Act
            alertService.confiscate(50L, 10L, req);

            // Assert
            ArgumentCaptor<Alert> alertCaptor = ArgumentCaptor.forClass(Alert.class);
            verify(alertRepo).save(alertCaptor.capture());
            assertThat(alertCaptor.getValue().getStatus()).isEqualTo(AlertStatus.CONFISCATED);

            ArgumentCaptor<AlertAck> ackCaptor = ArgumentCaptor.forClass(AlertAck.class);
            verify(ackRepo).save(ackCaptor.capture());
            AlertAck savedAck = ackCaptor.getValue();
            assertThat(savedAck.getHandlingForm()).isEqualTo("Tịch thu thiết bị");
            assertThat(savedAck.getHandlingNote()).isEqualTo("Vi phạm quy chế");
            assertThat(savedAck.getConfiscatedAt()).isNotNull();

            verify(auditService).log(10L, "ALERT_CONFISCATE", "alert", 50L, null);
        }
    }

    // ====================================================================
    // NHÓM 4: listForOfficer() - Danh sách alert theo vai trò
    // ====================================================================
    @Nested
    @DisplayName("listForOfficer()")
    class ListForOfficerTests {

        @Test
        @DisplayName("QT xem được toàn bộ alert")
        void qtShouldSeeAllAlerts() {
            // Arrange
            Officer qt = new Officer();
            qt.setId(1L);
            qt.setRole(UserRole.QT);
            when(officerRepo.findById(1L)).thenReturn(Optional.of(qt));
            when(alertRepo.findTop100ByOrderByCreatedAtDesc()).thenReturn(List.of(alert));

            // Act
            List<AlertListItem> result = alertService.listForOfficer(1L, null);

            // Assert
            assertThat(result).hasSize(1);
            verify(alertRepo).findTop100ByOrderByCreatedAtDesc();
        }

        @Test
        @DisplayName("CB2 chỉ xem được alert ESCALATED của mình")
        void cb2ShouldSeeOnlyEscalatedAlerts() {
            // Arrange
            Officer cb2 = new Officer();
            cb2.setId(2L);
            cb2.setRole(UserRole.CB2);
            when(officerRepo.findById(2L)).thenReturn(Optional.of(cb2));
            when(alertRepo.findByEscalatedToAndStatusOrderByCreatedAtDesc(2L, AlertStatus.ESCALATED))
                    .thenReturn(List.of(alert));

            // Act
            List<AlertListItem> result = alertService.listForOfficer(2L, "ESCALATED");

            // Assert
            verify(alertRepo).findByEscalatedToAndStatusOrderByCreatedAtDesc(2L, AlertStatus.ESCALATED);
        }

        @Test
        @DisplayName("CB1 chỉ xem được alert được giao cho mình")
        void cb1ShouldSeeOnlyAssignedAlerts() {
            // Arrange
            Officer cb1Officer = new Officer();
            cb1Officer.setId(10L);
            cb1Officer.setRole(UserRole.CB1);
            when(officerRepo.findById(10L)).thenReturn(Optional.of(cb1Officer));
            when(alertRepo.findByAssignedToAndStatusOrderByCreatedAtDesc(10L, AlertStatus.NEW))
                    .thenReturn(List.of(alert));

            // Act
            List<AlertListItem> result = alertService.listForOfficer(10L, "NEW");

            // Assert
            verify(alertRepo).findByAssignedToAndStatusOrderByCreatedAtDesc(10L, AlertStatus.NEW);
        }

        @Test
        @DisplayName("Ném 401 khi officer không tồn tại")
        void shouldThrow401WhenOfficerNotFound() {
            // Arrange
            when(officerRepo.findById(999L)).thenReturn(Optional.empty());

            // Act & Assert
            assertThatThrownBy(() -> alertService.listForOfficer(999L, null))
                    .isInstanceOf(ResponseStatusException.class)
                    .satisfies(ex -> {
                        ResponseStatusException rse = (ResponseStatusException) ex;
                        assertThat(rse.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
                    });
        }
    }
}