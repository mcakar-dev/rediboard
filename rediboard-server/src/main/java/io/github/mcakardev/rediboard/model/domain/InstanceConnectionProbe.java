package io.github.mcakardev.rediboard.model.domain;

public record InstanceConnectionProbe(long latencyMs, String serverInfo, int databases) {}
