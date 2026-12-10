package vn.quankhu.baove.blocklist;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import vn.quankhu.baove.audit.AuditService;
import vn.quankhu.baove.blocklist.dto.BlocklistResponse;
import vn.quankhu.baove.blocklist.dto.ProposalListItem;
import vn.quankhu.baove.blocklist.dto.ProposeDomainRequest;
import vn.quankhu.baove.officer.OfficerRepository;

import java.time.Instant;
import java.util.List;

@Service
public class BlocklistService {

    private static final Logger log = LoggerFactory.getLogger(BlocklistService.class);

    private final BlockDomainRepository domainRepo;
    private final BlocklistVersionRepository versionRepo;
    private final OfficerRepository officerRepo;
    private final AuditService auditService;

    public BlocklistService(BlockDomainRepository domainRepo,
                            BlocklistVersionRepository versionRepo,
                            OfficerRepository officerRepo,
                            AuditService auditService) {
        this.domainRepo = domainRepo;
        this.versionRepo = versionRepo;
        this.officerRepo = officerRepo;
        this.auditService = auditService;
    }

    public BlocklistResponse getPublicBlocklist() {
        int currentVersion = versionRepo.findMaxVersion();
        List<BlockDomain> active = domainRepo.findByStatusOrderByDomainAsc(BlockStatus.ACTIVE);
        return new BlocklistResponse(
                currentVersion,
                active.stream()
                        .map(d -> new BlocklistResponse.DomainItem(d.getDomain(), d.getCategory().name()))
                        .toList()
        );
    }

    @Transactional
    public ProposalListItem propose(Long officerId, ProposeDomainRequest req) {
        if (req.domain() == null || req.domain().isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu domain");
        if (req.category() == null || req.category().isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu category");

        String normDomain = req.domain().trim().toLowerCase();
        if (domainRepo.findByDomainIgnoreCase(normDomain).isPresent())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Domain đã có trong danh sách");

        BlockDomain d = new BlockDomain();
        d.setDomain(normDomain);
        try {
            d.setCategory(BlockCategory.valueOf(req.category().toUpperCase()));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Category không hợp lệ: " + req.category());
        }
        d.setStatus(BlockStatus.PENDING);
        d.setProposedBy(officerId);
        d.setProposedNote(req.note());
        d = domainRepo.save(d);
        log.info("[BLOCKLIST PROPOSE] id={} domain={} by={}", d.getId(), normDomain, officerId);
        return toItem(d);
    }

    public List<ProposalListItem> listProposals(String statusFilter) {
        BlockStatus status = (statusFilter == null || statusFilter.isBlank())
                ? BlockStatus.PENDING
                : BlockStatus.valueOf(statusFilter.toUpperCase());
        return domainRepo.findByStatusOrderByCreatedAtDesc(status).stream()
                .map(this::toItem)
                .toList();
    }

    @Transactional
    public ProposalListItem approve(Long domainId, Long adminId) {
        BlockDomain d = domainRepo.findById(domainId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Domain không tồn tại"));
        if (d.getStatus() == BlockStatus.ACTIVE)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Đã được duyệt rồi");

        int newVersion = versionRepo.findMaxVersion() + 1;
        d.setStatus(BlockStatus.ACTIVE);
        d.setApprovedBy(adminId);
        d.setApprovedAt(Instant.now());
        d.setVersionAdded(newVersion);
        domainRepo.save(d);

        versionRepo.insertVersion(
                newVersion,
                "{\"added\":[\"" + d.getDomain() + "\"],\"removed\":[]}",
                adminId
        );

        log.info("[BLOCKLIST APPROVE] id={} domain={} version={} by={}",
                d.getId(), d.getDomain(), newVersion, adminId);

        auditService.log(adminId, "BLOCKLIST_APPROVE", "block_domain", domainId, null);
        return toItem(d);
    }

    @Transactional
    public ProposalListItem reject(Long domainId, Long adminId) {
        BlockDomain d = domainRepo.findById(domainId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Domain không tồn tại"));
        d.setStatus(BlockStatus.REJECTED);
        d.setApprovedBy(adminId);
        d.setApprovedAt(Instant.now());
        domainRepo.save(d);
        log.info("[BLOCKLIST REJECT] id={} domain={} by={}", d.getId(), d.getDomain(), adminId);
        auditService.log(adminId, "BLOCKLIST_REJECT", "block_domain", domainId, null);
        return toItem(d);
    }

    private ProposalListItem toItem(BlockDomain d) {
        return new ProposalListItem(
                d.getId(),
                d.getDomain(),
                d.getCategory().name(),
                d.getStatus().name(),
                d.getProposedBy(),
                d.getProposedNote(),
                d.getVersionAdded(),
                d.getCreatedAt()
        );
    }

    public ProposalListItem getProposalById(Long domainId) {
        BlockDomain d = domainRepo.findById(domainId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Domain không tồn tại"));
        return toItem(d);
    }
}