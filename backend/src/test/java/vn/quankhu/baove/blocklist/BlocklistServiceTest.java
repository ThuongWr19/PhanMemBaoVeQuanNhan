package vn.quankhu.baove.blocklist;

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
import vn.quankhu.baove.audit.AuditService;
import vn.quankhu.baove.blocklist.dto.BlocklistResponse;
import vn.quankhu.baove.blocklist.dto.ProposalListItem;
import vn.quankhu.baove.blocklist.dto.ProposeDomainRequest;
import vn.quankhu.baove.officer.OfficerRepository;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("BlocklistService Unit Tests")
class BlocklistServiceTest {

    @Mock private BlockDomainRepository domainRepo;
    @Mock private BlocklistVersionRepository versionRepo;
    @Mock private OfficerRepository officerRepo;
    @Mock private AuditService auditService;

    @InjectMocks
    private BlocklistService blocklistService;

    @Nested
    @DisplayName("getPublicBlocklist()")
    class GetPublicBlocklistTests {

        @Test
        @DisplayName("Trả về danh sách domain ACTIVE với version mới nhất")
        void shouldReturnActiveDomainsWithLatestVersion() {
            // Arrange
            when(versionRepo.findMaxVersion()).thenReturn(5);
            BlockDomain d1 = new BlockDomain();
            d1.setDomain("vn88.com");
            d1.setCategory(BlockCategory.GAMBLING);
            d1.setStatus(BlockStatus.ACTIVE);

            BlockDomain d2 = new BlockDomain();
            d2.setDomain("w88.com");
            d2.setCategory(BlockCategory.GAMBLING);
            d2.setStatus(BlockStatus.ACTIVE);

            when(domainRepo.findByStatusOrderByDomainAsc(BlockStatus.ACTIVE))
                    .thenReturn(List.of(d1, d2));

            // Act
            BlocklistResponse result = blocklistService.getPublicBlocklist();

            // Assert
            assertThat(result.version()).isEqualTo(5);
            assertThat(result.domains()).hasSize(2);
            assertThat(result.domains().get(0).domain()).isEqualTo("vn88.com");
            assertThat(result.domains().get(0).category()).isEqualTo("GAMBLING");
        }

        @Test
        @DisplayName("Trả về version 0 khi chưa có version nào")
        void shouldReturnVersionZeroWhenNoVersions() {
            // Arrange
            when(versionRepo.findMaxVersion()).thenReturn(0);
            when(domainRepo.findByStatusOrderByDomainAsc(BlockStatus.ACTIVE))
                    .thenReturn(List.of());

            // Act
            BlocklistResponse result = blocklistService.getPublicBlocklist();

            // Assert
            assertThat(result.version()).isEqualTo(0);
            assertThat(result.domains()).isEmpty();
        }
    }

    @Nested
    @DisplayName("propose()")
    class ProposeTests {

        @Test
        @DisplayName("Đề xuất domain thành công, chuyển về chữ thường")
        void shouldProposeSuccessfullyAndNormalizeDomain() {
            // Arrange
            ProposeDomainRequest req = new ProposeDomainRequest(
                    "VN88.COM", "GAMBLING", "Trang cờ bạc mới"
            );
            when(domainRepo.findByDomainIgnoreCase("vn88.com")).thenReturn(Optional.empty());
            when(domainRepo.save(any(BlockDomain.class))).thenAnswer(inv -> {
                BlockDomain d = inv.getArgument(0);
                d.setId(1L);
                return d;
            });

            // Act
            ProposalListItem result = blocklistService.propose(10L, req);

            // Assert
            ArgumentCaptor<BlockDomain> captor = ArgumentCaptor.forClass(BlockDomain.class);
            verify(domainRepo).save(captor.capture());

            BlockDomain saved = captor.getValue();
            assertThat(saved.getDomain()).isEqualTo("vn88.com");
            assertThat(saved.getCategory()).isEqualTo(BlockCategory.GAMBLING);
            assertThat(saved.getStatus()).isEqualTo(BlockStatus.PENDING);
            assertThat(saved.getProposedBy()).isEqualTo(10L);
            assertThat(saved.getProposedNote()).isEqualTo("Trang cờ bạc mới");

            assertThat(result.domain()).isEqualTo("vn88.com");
            assertThat(result.status()).isEqualTo("PENDING");
        }

        @Test
        @DisplayName("Ném 409 khi domain đã tồn tại")
        void shouldThrow409WhenDomainExists() {
            // Arrange
            ProposeDomainRequest req = new ProposeDomainRequest("vn88.com", "GAMBLING", "");
            BlockDomain existing = new BlockDomain();
            when(domainRepo.findByDomainIgnoreCase("vn88.com")).thenReturn(Optional.of(existing));

            // Act & Assert
            assertThatThrownBy(() -> blocklistService.propose(10L, req))
                    .isInstanceOf(ResponseStatusException.class)
                    .satisfies(ex -> {
                        ResponseStatusException rse = (ResponseStatusException) ex;
                        assertThat(rse.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
                    });
        }

        @Test
        @DisplayName("Ném 400 khi thiếu domain")
        void shouldThrow400WhenDomainMissing() {
            // Arrange
            ProposeDomainRequest req = new ProposeDomainRequest("", "GAMBLING", "");

            // Act & Assert
            assertThatThrownBy(() -> blocklistService.propose(10L, req))
                    .isInstanceOf(ResponseStatusException.class)
                    .satisfies(ex -> {
                        ResponseStatusException rse = (ResponseStatusException) ex;
                        assertThat(rse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    });
        }

        @Test
        @DisplayName("Ném 400 khi category không hợp lệ")
        void shouldThrow400WhenCategoryInvalid() {
            // Arrange
            ProposeDomainRequest req = new ProposeDomainRequest("test.com", "INVALID_CAT", "");
            when(domainRepo.findByDomainIgnoreCase("test.com")).thenReturn(Optional.empty());

            // Act & Assert
            assertThatThrownBy(() -> blocklistService.propose(10L, req))
                    .isInstanceOf(ResponseStatusException.class)
                    .satisfies(ex -> {
                        ResponseStatusException rse = (ResponseStatusException) ex;
                        assertThat(rse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                        assertThat(rse.getReason()).contains("Category không hợp lệ");
                    });
        }
    }

    @Nested
    @DisplayName("approve()")
    class ApproveTests {

        @Test
        @DisplayName("Duyệt domain thành công, tạo version mới")
        void shouldApproveAndCreateNewVersion() {
            // Arrange
            BlockDomain domain = new BlockDomain();
            domain.setId(1L);
            domain.setDomain("vn88.com");
            domain.setCategory(BlockCategory.GAMBLING);
            domain.setStatus(BlockStatus.PENDING);

            when(domainRepo.findById(1L)).thenReturn(Optional.of(domain));
            when(versionRepo.findMaxVersion()).thenReturn(5);

            // Act
            ProposalListItem result = blocklistService.approve(1L, 20L);

            // Assert
            ArgumentCaptor<BlockDomain> domainCaptor = ArgumentCaptor.forClass(BlockDomain.class);
            verify(domainRepo).save(domainCaptor.capture());

            BlockDomain saved = domainCaptor.getValue();
            assertThat(saved.getStatus()).isEqualTo(BlockStatus.ACTIVE);
            assertThat(saved.getApprovedBy()).isEqualTo(20L);
            assertThat(saved.getApprovedAt()).isNotNull();
            assertThat(saved.getVersionAdded()).isEqualTo(6);

            verify(versionRepo).insertVersion(eq(6), contains("vn88.com"), eq(20L));
            verify(auditService).log(20L, "BLOCKLIST_APPROVE", "block_domain", 1L, null);

            assertThat(result.status()).isEqualTo("ACTIVE");
            assertThat(result.versionAdded()).isEqualTo(6);
        }

        @Test
        @DisplayName("Ném 400 khi domain đã được duyệt rồi")
        void shouldThrow400WhenAlreadyApproved() {
            // Arrange
            BlockDomain domain = new BlockDomain();
            domain.setId(1L);
            domain.setStatus(BlockStatus.ACTIVE);
            when(domainRepo.findById(1L)).thenReturn(Optional.of(domain));

            // Act & Assert
            assertThatThrownBy(() -> blocklistService.approve(1L, 20L))
                    .isInstanceOf(ResponseStatusException.class)
                    .satisfies(ex -> {
                        ResponseStatusException rse = (ResponseStatusException) ex;
                        assertThat(rse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    });

            verify(versionRepo, never()).insertVersion(anyInt(), anyString(), anyLong());
        }
    }

    @Nested
    @DisplayName("reject()")
    class RejectTests {

        @Test
        @DisplayName("Từ chối domain thành công")
        void shouldRejectSuccessfully() {
            // Arrange
            BlockDomain domain = new BlockDomain();
            domain.setId(1L);
            domain.setDomain("test.com");
            domain.setCategory(BlockCategory.GAMBLING);
            domain.setStatus(BlockStatus.PENDING);
            when(domainRepo.findById(1L)).thenReturn(Optional.of(domain));

            // Act
            ProposalListItem result = blocklistService.reject(1L, 20L);

            // Assert
            ArgumentCaptor<BlockDomain> captor = ArgumentCaptor.forClass(BlockDomain.class);
            verify(domainRepo).save(captor.capture());
            assertThat(captor.getValue().getStatus()).isEqualTo(BlockStatus.REJECTED);
            verify(auditService).log(20L, "BLOCKLIST_REJECT", "block_domain", 1L, null);
            assertThat(result.status()).isEqualTo("REJECTED");
        }
    }
}