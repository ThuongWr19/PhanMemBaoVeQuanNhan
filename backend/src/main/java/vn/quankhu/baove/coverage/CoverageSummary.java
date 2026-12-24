package vn.quankhu.baove.coverage;

import java.time.Instant;

/** rosterImportedAt = null khi chưa nhập file quân số. */
public record CoverageSummary(String unitName, int total, int approved, Instant rosterImportedAt) {}
