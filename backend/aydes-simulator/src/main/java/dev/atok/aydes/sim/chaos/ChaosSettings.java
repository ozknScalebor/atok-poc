package dev.atok.aydes.sim.chaos;

/** Fault injection for one simulated service. */
public record ChaosSettings(boolean outage, int latencyMs, double errorRate) {

    public static final ChaosSettings NONE = new ChaosSettings(false, 0, 0);
}
