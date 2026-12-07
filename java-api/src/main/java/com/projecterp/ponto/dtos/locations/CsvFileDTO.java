package com.projecterp.ponto.dtos.locations;

/** a CSV download: file name, data lines (without the header) and the content (UTF-8 with BOM, ";" separated) */
public record CsvFileDTO(String fileName, int lines, String content) {}
