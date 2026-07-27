package com.clgexam.common.dto.admin;

import com.fasterxml.jackson.annotation.JsonProperty;

public record StudentImportResponse(
        @JsonProperty("inserted_count") int insertedCount,
        @JsonProperty("skipped_duplicates") int skippedDuplicates,
        @JsonProperty("total_rows") int totalRows
) {
}
