package vn.quankhu.baove.fieldcheck;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import vn.quankhu.baove.common.OfficerUnitAccessService;
import vn.quankhu.baove.device.Device;
import vn.quankhu.baove.device.DeviceRepository;
import vn.quankhu.baove.fieldcheck.dto.FieldCheckRequest;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class FieldCheckServiceTest {

    private static final String SECRET = "test-secret";
    private static final String CODE = "machine-1";

    @Mock private FieldCheckRepository repo;
    @Mock private DeviceRepository deviceRepo;
    @Mock private JdbcTemplate jdbc;
    @Mock private OfficerUnitAccessService unitAccess;

    private FieldCheckService service;

    @BeforeEach
    void setUp() {
        service = new FieldCheckService(repo, deviceRepo, jdbc, unitAccess);
        ReflectionTestUtils.setField(service, "machineSecret", SECRET);
        Device d = new Device();
        d.setMachineCode(CODE);
        d.setSoldierId(5L);
        when(deviceRepo.findByMachineCode(CODE)).thenReturn(Optional.of(d));
        when(jdbc.queryForList(anyString(), eq(Long.class), any(Object[].class))).thenReturn(List.of(9L));
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @ParameterizedTest(name = "app gửi {0}, chữ ký {1} -> {2}")
    @CsvSource(nullValues = "null", value = {
            "null, ok, OK",
            "null, sai, MISMATCH",
            "null, null, MANUAL",
            "OK, null, MANUAL",
            "OK, sai, MISMATCH",
            "OFFLINE, null, OFFLINE"
    })
    @DisplayName("Kết quả do chữ ký QR quyết định, không do app tự nhận")
    void resultFollowsSignature(String result, String signature, String expected) {
        String sig = "ok".equals(signature) ? FieldCheckService.sign(SECRET, CODE) : signature;

        assertThat(service.record(1L, new FieldCheckRequest(CODE, sig, result, null)).result())
                .isEqualTo(expected);
    }

    @Test
    @DisplayName("Máy ngoài đơn vị: từ chối và không ghi nhận")
    void rejectsOtherUnit() {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN))
                .when(unitAccess).requireUnitAllowed(any(), eq(9L));

        assertThatThrownBy(() -> service.record(1L, new FieldCheckRequest(CODE, null, null, null)))
                .isInstanceOf(ResponseStatusException.class);
        verify(repo, never()).save(any());
    }
}
