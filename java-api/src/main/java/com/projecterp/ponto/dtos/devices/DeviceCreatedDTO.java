package com.projecterp.ponto.dtos.devices;

/** the new device and its QR code */
public record DeviceCreatedDTO(Integer id, String name, String tenant, String location, DeviceQrDTO qr) {}
