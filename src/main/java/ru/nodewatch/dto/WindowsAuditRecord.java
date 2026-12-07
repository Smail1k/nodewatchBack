package ru.nodewatch.dto;

/** Распознанное событие может отсутствовать, но исходная позиция должна оставаться проверяемой. */
public record WindowsAuditRecord(long recordId, String fingerprint, AuditEventMessage event) { }
