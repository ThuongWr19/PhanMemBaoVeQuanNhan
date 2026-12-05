package vn.quankhu.baove.blocklist;

import org.springframework.web.bind.annotation.*;
import vn.quankhu.baove.blocklist.dto.BlocklistResponse;

@RestController
@RequestMapping("/api/public/blocklist")
public class PublicBlocklistController {

    private final BlocklistService service;

    public PublicBlocklistController(BlocklistService service) {
        this.service = service;
    }

    @GetMapping
    public BlocklistResponse current() {
        return service.getPublicBlocklist();
    }
}