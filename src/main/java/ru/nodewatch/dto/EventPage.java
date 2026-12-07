package ru.nodewatch.dto;

import java.time.Instant;
import java.util.List;

public record EventPage(Instant serverTime, List<AuditEventMessage> items,
                        int page, int size, long totalElements) { }
