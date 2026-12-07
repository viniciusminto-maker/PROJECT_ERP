package com.projecterp.ponto.dtos.tenants;

/** a stored attachment to download */
public record AttachmentFileDTO(String name, String type, byte[] content) {}
