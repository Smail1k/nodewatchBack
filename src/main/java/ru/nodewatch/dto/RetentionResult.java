package ru.nodewatch.dto;

public record RetentionResult(int metricsDeleted, int eventsDeleted, int alertsDeleted,
                              long invalidRecoveredAlerts) { }
