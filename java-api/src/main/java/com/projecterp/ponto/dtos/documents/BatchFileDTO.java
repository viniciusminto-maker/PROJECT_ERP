package com.projecterp.ponto.dtos.documents;

/** the ZIP of a batch: file name, bytes, files included and skipped */
public record BatchFileDTO(String fileName, byte[] zip, int files, int skipped) {}
