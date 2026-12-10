package vn.quankhu.baove.blocklist;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import vn.quankhu.baove.blocklist.dto.ProposalListItem;

import java.util.List;

@RestController
@RequestMapping("/api/admin/blocklist")
public class AdminBlocklistController {

    private final BlocklistService service;

    public AdminBlocklistController(BlocklistService service) {
        this.service = service;
    }

    @GetMapping("/proposals")
    public List<ProposalListItem> proposals(
            @RequestParam(value = "status", required = false) String status) {
        return service.listProposals(status);
    }

    @PostMapping("/{id}/approve")
    public ProposalListItem approve(@PathVariable("id") Long id, Authentication auth) {
        Long adminId = Long.parseLong(auth.getName());
        return service.approve(id, adminId);
    }

    @PostMapping("/{id}/reject")
    public ProposalListItem reject(@PathVariable("id") Long id, Authentication auth) {
        Long adminId = Long.parseLong(auth.getName());
        return service.reject(id, adminId);
    }
    
    @GetMapping("/proposals/{id}")
    public ProposalListItem proposalDetail(@PathVariable("id") Long id) {
        return service.getProposalById(id);
    }
}