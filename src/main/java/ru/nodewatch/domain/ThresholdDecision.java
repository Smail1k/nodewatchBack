package ru.nodewatch.domain;

public record ThresholdDecision(ThresholdState state, Action action) {
    public enum Action { NONE, RAISE, RECOVER }
}
