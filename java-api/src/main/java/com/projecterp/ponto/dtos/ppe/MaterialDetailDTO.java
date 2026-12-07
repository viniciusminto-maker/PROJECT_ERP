package com.projecterp.ponto.dtos.ppe;

import java.util.List;

/** a material, its stock per warehouse and its CA in the official registry (null when the CA is not there) */
public record MaterialDetailDTO(MaterialDTO material, List<MaterialStockDTO> stock, CaDTO officialCa) {}
