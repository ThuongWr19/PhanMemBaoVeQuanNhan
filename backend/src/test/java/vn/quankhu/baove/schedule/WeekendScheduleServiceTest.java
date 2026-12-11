package vn.quankhu.baove.schedule;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.quankhu.baove.command.CommandQueue;
import vn.quankhu.baove.common.OfficerUnitAccessService;
import vn.quankhu.baove.officer.OfficerRepository;
import vn.quankhu.baove.unit.UnitRepository;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("WeekendScheduleService Unit Tests")
class WeekendScheduleServiceTest {

    @Mock private WeekendWindowRepository repo;
    @Mock private UnitRepository unitRepo;
    @Mock private OfficerRepository officerRepo;
    @Mock private OfficerUnitAccessService unitAccess;
    @Mock private CommandQueue commandQueue;
    @Mock private JdbcTemplate jdbc;

    @InjectMocks
    private WeekendScheduleService service;

    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    @Nested
    @DisplayName("stateAt() - Xác định trạng thái khung")
    class StateAtTests {

        @Test
        @DisplayName("Trong khung REGULAR mặc định (Thứ Bảy)")
        void shouldBeActiveOnSaturday() {
            // Arrange: Thứ Bảy 14:00
            ZonedDateTime saturday = ZonedDateTime.of(2026, 12, 12, 14, 0, 0, 0, ZONE);
            Instant t = saturday.toInstant();

            when(repo.findCovering(t, null)).thenReturn(List.of());

            // Act
            WeekendScheduleService.WindowState state = service.stateAt(null, t);

            // Assert
            assertThat(state.active()).isTrue();
            assertThat(state.start()).isNotNull();
            assertThat(state.end()).isNotNull();
        }

        @Test
        @DisplayName("Trong khung REGULAR mặc định (Chủ nhật)")
        void shouldBeActiveOnSunday() {
            // Arrange: Chủ nhật 10:00
            ZonedDateTime sunday = ZonedDateTime.of(2026, 12, 13, 10, 0, 0, 0, ZONE);
            Instant t = sunday.toInstant();

            when(repo.findCovering(t, null)).thenReturn(List.of());

            // Act
            WeekendScheduleService.WindowState state = service.stateAt(null, t);

            // Assert
            assertThat(state.active()).isTrue();
        }

        @Test
        @DisplayName("Ngoài khung (Thứ Hai)")
        void shouldBeInactiveOnMonday() {
            // Arrange: Thứ Hai 09:00
            ZonedDateTime monday = ZonedDateTime.of(2026, 12, 14, 9, 0, 0, 0, ZONE);
            Instant t = monday.toInstant();

            when(repo.findCovering(t, null)).thenReturn(List.of());

            // Act
            WeekendScheduleService.WindowState state = service.stateAt(null, t);

            // Assert
            assertThat(state.active()).isFalse();
        }

        @Test
        @DisplayName("Khung SUSPENSION phủ lên khung REGULAR → tắt")
        void suspensionShouldOverrideRegular() {
            // Arrange: Thứ Bảy nhưng có lệnh hủy
            ZonedDateTime saturday = ZonedDateTime.of(2026, 12, 12, 14, 0, 0, 0, ZONE);
            Instant t = saturday.toInstant();

            WeekendWindow suspension = new WeekendWindow();
            suspension.setKind(WeekendKind.SUSPENSION);
            suspension.setStartAt(saturday.minusHours(1).toInstant());
            suspension.setEndAt(saturday.plusHours(5).toInstant());

            when(repo.findCovering(t, null)).thenReturn(List.of(suspension));

            // Act
            WeekendScheduleService.WindowState state = service.stateAt(null, t);

            // Assert
            assertThat(state.active()).isFalse();
        }

        @Test
        @DisplayName("Khung EXTRA mở thêm ngoài cuối tuần → bật")
        void extraWindowShouldActivateOutsideWeekend() {
            // Arrange: Thứ Hai nhưng có khung EXTRA
            ZonedDateTime monday = ZonedDateTime.of(2026, 12, 14, 9, 0, 0, 0, ZONE);
            Instant t = monday.toInstant();

            WeekendWindow extra = new WeekendWindow();
            extra.setKind(WeekendKind.EXTRA);
            extra.setStartAt(monday.minusHours(1).toInstant());
            extra.setEndAt(monday.plusHours(3).toInstant());

            when(repo.findCovering(t, null)).thenReturn(List.of(extra));

            // Act
            WeekendScheduleService.WindowState state = service.stateAt(null, t);

            // Assert
            assertThat(state.active()).isTrue();
            assertThat(state.start()).isEqualTo(extra.getStartAt());
            assertThat(state.end()).isEqualTo(extra.getEndAt());
        }
    }

    @Nested
    @DisplayName("windowKey()")
    class WindowKeyTests {

        @Test
        @DisplayName("Trả về FRAME_<timestamp> khi đang trong khung")
        void shouldReturnFrameKeyWhenActive() {
            // Arrange
            ZonedDateTime saturday = ZonedDateTime.of(2026, 12, 12, 14, 0, 0, 0, ZONE);
            Instant t = saturday.toInstant();

            WeekendWindow regular = new WeekendWindow();
            regular.setKind(WeekendKind.REGULAR);
            regular.setStartAt(saturday.withHour(0).withMinute(0).toInstant());
            regular.setEndAt(saturday.plusDays(1).withHour(23).withMinute(59).toInstant());

            when(repo.findCovering(t, null)).thenReturn(List.of(regular));

            // Act
            String key = service.windowKey(null, t);

            // Assert
            assertThat(key).startsWith("FRAME_");
            assertThat(key).isEqualTo("FRAME_" + regular.getStartAt().toEpochMilli());
        }

        @Test
        @DisplayName("Trả về null khi ngoài khung")
        void shouldReturnNullWhenInactive() {
            // Arrange: Thứ Hai
            ZonedDateTime monday = ZonedDateTime.of(2026, 12, 14, 9, 0, 0, 0, ZONE);
            Instant t = monday.toInstant();

            when(repo.findCovering(t, null)).thenReturn(List.of());

            // Act
            String key = service.windowKey(null, t);

            // Assert
            assertThat(key).isNull();
        }
    }

    @Nested
    @DisplayName("publicState()")
    class PublicStateTests {

        @Test
        @DisplayName("Trả về thông tin khung đầy đủ khi đang active")
        void shouldReturnFullStateWhenActive() {
            // Arrange
            ZonedDateTime saturday = ZonedDateTime.of(2026, 12, 12, 14, 0, 0, 0, ZONE);
            Instant t = saturday.toInstant();

            when(repo.findCovering(t, null)).thenReturn(List.of());

            // Act
            var state = service.publicState(null, t);

            // Assert
            assertThat(state.get("active")).isEqualTo(true);
            assertThat(state.get("timezone")).isEqualTo("Asia/Ho_Chi_Minh");
            assertThat(state.get("serverTime")).isNotNull();
            assertThat(state.get("startAt")).isNotNull();
            assertThat(state.get("endAt")).isNotNull();
        }

        @Test
        @DisplayName("Khi ngoài khung, trả về thời điểm bắt đầu khung kế tiếp")
        void shouldReturnNextWindowStartWhenInactive() {
            // Arrange: Thứ Hai
            ZonedDateTime monday = ZonedDateTime.of(2026, 12, 14, 9, 0, 0, 0, ZONE);
            Instant t = monday.toInstant();

            when(repo.findCovering(t, null)).thenReturn(List.of());
            when(repo.findUpcoming(any(), any())).thenReturn(List.of());

            // Act
            var state = service.publicState(null, t);

            // Assert
            assertThat(state.get("active")).isEqualTo(false);
            assertThat(state.get("startAt")).isNotNull();
            // startAt phải là Thứ Bảy tiếp theo
            Instant start = Instant.parse(state.get("startAt").toString());
            DayOfWeek dow = start.atZone(ZONE).getDayOfWeek();
            assertThat(dow).isEqualTo(DayOfWeek.SATURDAY);
        }
    }
}