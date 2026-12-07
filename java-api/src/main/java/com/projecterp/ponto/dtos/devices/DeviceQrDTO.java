package com.projecterp.ponto.dtos.devices;

/** what the QR code carries (read by the app at pairing): format version, API address and the device token */
public record DeviceQrDTO(int v, String base, String deviceToken) {}
