package com.projecterp.ponto.dtos.ppe;

import java.time.OffsetDateTime;

/** the official CA registry (master): how many CAs, last download and whether a download is running now */
public record CaRegistryStatusDTO(int caCount, OffsetDateTime updatedAt, boolean updating) {}
