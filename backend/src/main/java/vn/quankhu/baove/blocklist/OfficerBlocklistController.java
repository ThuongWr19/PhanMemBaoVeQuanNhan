package vn.quankhu.baove.blocklist;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import vn.quankhu.baove.blocklist.dto.ProposalListItem;
import vn.quankhu.baove.blocklist.dto.ProposeDomainRequest;

import java.util.List;

@RestController
@RequestMapping("/api/cb1/blocklist")
public class OfficerBlocklistController {

    private final BlocklistService service;

    public OfficerBlocklistController(BlocklistService service) {
        this.service = service;
    }

    @PostMapping("/propose")
    public ProposalListItem propose(@RequestBody ProposeDomainRequest req, Authentication auth) {
        Long officerId = Long.parseLong(auth.getName());
        return service.propose(officerId, req);
    }

    @GetMapping("/proposals")
    public List<ProposalListItem> proposals(
            @RequestParam(value = "status", required = false) String status) {
        return service.listProposals(status);
    }

    @GetMapping("/proposals/{id}")
    public ProposalListItem proposalDetail(@PathVariable("id") Long id) {
        return service.getProposalById(id);
    }
}