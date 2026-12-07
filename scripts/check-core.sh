#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
output=$(mktemp -d "${TMPDIR:-/tmp}/nodewatch-core.XXXXXX")
trap 'rm -rf "$output"' EXIT HUP INT TERM
javac --release 21 -Xlint:all -Werror -d "$output" \
    src/main/java/ru/nodewatch/domain/FailedLoginWindow.java \
    src/test/java/ru/nodewatch/domain/FailedLoginChecks.java \
    src/main/java/ru/nodewatch/domain/Freshness.java \
    src/main/java/ru/nodewatch/domain/CounterMath.java \
    src/main/java/ru/nodewatch/domain/ThresholdState.java \
    src/main/java/ru/nodewatch/domain/ImmediateRuleEvaluator.java \
    src/test/java/ru/nodewatch/domain/ImmediateRuleChecks.java \
    src/main/java/ru/nodewatch/domain/ThresholdDecision.java \
    src/main/java/ru/nodewatch/domain/ThresholdEvaluator.java \
    src/test/java/ru/nodewatch/domain/ThresholdChecks.java \
    src/test/java/ru/nodewatch/domain/CounterChecks.java \
    src/main/java/ru/nodewatch/domain/MetricSample.java \
    src/main/java/ru/nodewatch/domain/CsvEncoder.java \
    src/test/java/ru/nodewatch/domain/CsvChecks.java \
    src/test/java/ru/nodewatch/domain/DomainChecks.java
java -cp "$output" ru.nodewatch.domain.DomainChecks
