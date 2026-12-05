package vn.quankhu.baove.blocklist.dto;

import java.time.Instant;

public record ProposalListItem(
        Long id,
        String domain,
        String category,
        String status,
        Long proposedBy,
        String proposedNote,
        Integer versionAdded,
        Instant createdAt
) {}