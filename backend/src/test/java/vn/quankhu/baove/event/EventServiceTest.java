package vn.quankhu.baove.event;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import vn.quankhu.baove.alert.AlertService;
import vn.quankhu.baove.device.Device;
import vn.quankhu.baove.device.DeviceRepository;
import vn.quankhu.baove.event.dto.EventBatchRequest;
import vn.quankhu.baove.event.dto.EventBatchResponse;
import vn.quankhu.baove.event.dto.EventItem;
import vn.quankhu.baove.soldier.SoldierRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("EventService Unit Tests")
class EventServiceTest {

    @Mock private EventRepository eventRepo;
    @Mock private DeviceRepository deviceRepo;
    @Mock private SoldierRepository soldierRepo;
    @Mock private AlertService alertService;

    @InjectMocks
    private EventService eventService;

    private Device device;

    @BeforeEach
    void setUp() {
        // Inject secret qua reflection vì @Value không hoạt động với @InjectMocks
        ReflectionTestUtils.setField(eventService, "machineCodeSecret", "test-secret-key");

        device = new Device();
        device.setId(5L);
        device.setSoldierId(1L);
        device.setMachineCode("test-machine-code");
        device.setActive(true);
    }

    @Nested
    @DisplayName("ingest()")
    class IngestTests {

        @Test
        @DisplayName("Ingest event RED thành công, tạo alert")
        void shouldIngestRedEventAndCreateAlert() {
            // Arrange
            String qrSig = computeHmac("test-machine-code");

            EventItem item = new EventItem(
                    "evt-001", "DELIBERATE_ACCESS", "RED",
                    "vn88.com", "GAMBLING",
                    Instant.now(), "{\"test\":true}"
            );
            EventBatchRequest req = new EventBatchRequest(
                    "test-machine-code", qrSig, List.of(item)
            );

            when(deviceRepo.findByMachineCode("test-machine-code"))
                    .thenReturn(Optional.of(device));
            when(eventRepo.findByEventCode("evt-001")).thenReturn(Optional.empty());
            when(eventRepo.save(any(Event.class))).thenAnswer(inv -> {
                Event e = inv.getArgument(0);
                e.setId(100L);
                return e;
            });

            // Act
            EventBatchResponse result = eventService.ingest(req);

            // Assert
            assertThat(result.received()).isEqualTo(1);
            assertThat(result.accepted()).isEqualTo(1);
            assertThat(result.duplicated()).isEqualTo(0);

            verify(eventRepo, times(2)).save(any(Event.class)); // save 2 lần: lần đầu tạo, lần 2 đánh dấu processed
            verify(alertService).createFromEvent(any(Event.class));
        }

        @Test
        @DisplayName("Ingest event RECORD không tạo alert")
        void shouldIngestRecordEventWithoutAlert() {
            // Arrange
            String qrSig = computeHmac("test-machine-code");

            EventItem item = new EventItem(
                    "evt-002", "BLOCKED_VISIT", "RECORD",
                    "vn88.com", "GAMBLING",
                    Instant.now(), null
            );
            EventBatchRequest req = new EventBatchRequest(
                    "test-machine-code", qrSig, List.of(item)
            );

            when(deviceRepo.findByMachineCode("test-machine-code"))
                    .thenReturn(Optional.of(device));
            when(eventRepo.findByEventCode("evt-002")).thenReturn(Optional.empty());
            when(eventRepo.save(any(Event.class))).thenAnswer(inv -> {
                Event e = inv.getArgument(0);
                e.setId(101L);
                return e;
            });

            // Act
            EventBatchResponse result = eventService.ingest(req);

            // Assert
            assertThat(result.accepted()).isEqualTo(1);
            verify(alertService, never()).createFromEvent(any());
        }

        @Test
        @DisplayName("Bỏ qua event trùng (duplicated)")
        void shouldSkipDuplicatedEvents() {
            // Arrange
            String qrSig = computeHmac("test-machine-code");

            EventItem item = new EventItem(
                    "evt-dup", "DELIBERATE_ACCESS", "RED",
                    "vn88.com", "GAMBLING",
                    Instant.now(), null
            );
            EventBatchRequest req = new EventBatchRequest(
                    "test-machine-code", qrSig, List.of(item)
            );

            when(deviceRepo.findByMachineCode("test-machine-code"))
                    .thenReturn(Optional.of(device));
            when(eventRepo.findByEventCode("evt-dup")).thenReturn(Optional.of(new Event()));

            // Act
            EventBatchResponse result = eventService.ingest(req);

            // Assert
            assertThat(result.received()).isEqualTo(1);
            assertThat(result.accepted()).isEqualTo(0);
            assertThat(result.duplicated()).isEqualTo(1);

            verify(eventRepo, never()).save(any());
            verify(alertService, never()).createFromEvent(any());
        }

        @Test
        @DisplayName("Ném 401 khi machineCode không tồn tại")
        void shouldThrow401WhenDeviceNotFound() {
            // Arrange
            String qrSig = computeHmac("unknown-code");
            EventBatchRequest req = new EventBatchRequest(
                    "unknown-code", qrSig, List.of()
            );
            when(deviceRepo.findByMachineCode("unknown-code")).thenReturn(Optional.empty());

            // Act & Assert
            assertThatThrownBy(() -> eventService.ingest(req))
                    .isInstanceOf(ResponseStatusException.class)
                    .satisfies(ex -> {
                        ResponseStatusException rse = (ResponseStatusException) ex;
                        assertThat(rse.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
                    });
        }

        @Test
        @DisplayName("Ném 401 khi qrSignature sai")
        void shouldThrow401WhenSignatureInvalid() {
            // Arrange
            EventBatchRequest req = new EventBatchRequest(
                    "test-machine-code", "wrong-signature", List.of()
            );
            when(deviceRepo.findByMachineCode("test-machine-code"))
                    .thenReturn(Optional.of(device));

            // Act & Assert
            assertThatThrownBy(() -> eventService.ingest(req))
                    .isInstanceOf(ResponseStatusException.class)
                    .satisfies(ex -> {
                        ResponseStatusException rse = (ResponseStatusException) ex;
                        assertThat(rse.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
                    });
        }

        @Test
        @DisplayName("Ném 413 khi batch quá lớn (>50 events)")
        void shouldThrow413WhenBatchTooLarge() {
            // Arrange
            String qrSig = computeHmac("test-machine-code");
            List<EventItem> tooMany = java.util.stream.IntStream.range(0, 51)
                    .mapToObj(i -> new EventItem(
                            "evt-" + i, "BLOCKED_VISIT", "RECORD",
                            "test.com", null, Instant.now(), null
                    ))
                    .toList();
            EventBatchRequest req = new EventBatchRequest(
                    "test-machine-code", qrSig, tooMany
            );

            when(deviceRepo.findByMachineCode("test-machine-code"))
                    .thenReturn(Optional.of(device));

            // Act & Assert
            assertThatThrownBy(() -> eventService.ingest(req))
                    .isInstanceOf(ResponseStatusException.class)
                    .satisfies(ex -> {
                        ResponseStatusException rse = (ResponseStatusException) ex;
                        assertThat(rse.getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
                    });
        }

        @Test
        @DisplayName("Ném 403 khi device bị khóa (active=false)")
        void shouldThrow403WhenDeviceInactive() {
            // Arrange
            device.setActive(false);
            String qrSig = computeHmac("test-machine-code");
            EventBatchRequest req = new EventBatchRequest(
                    "test-machine-code", qrSig, List.of()
            );
            when(deviceRepo.findByMachineCode("test-machine-code"))
                    .thenReturn(Optional.of(device));

            // Act & Assert
            assertThatThrownBy(() -> eventService.ingest(req))
                    .isInstanceOf(ResponseStatusException.class)
                    .satisfies(ex -> {
                        ResponseStatusException rse = (ResponseStatusException) ex;
                        assertThat(rse.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
                    });
        }
    }

    /** Helper: tính HMAC-SHA256 giống như trong DeviceAuthService */
    private String computeHmac(String input) {
        try {
            javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
            mac.init(new javax.crypto.spec.SecretKeySpec(
                    "test-secret-key".getBytes(java.nio.charset.StandardCharsets.UTF_8),
                    "HmacSHA256"
            ));
            byte[] sig = mac.doFinal(input.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(sig);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}