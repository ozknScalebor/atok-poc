package dev.atok.server.shared;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;
import java.util.Map;

@ConfigurationProperties("atok")
public record AtokProperties(Security security, Auth auth, Aydes aydes, Tasks tasks, Tracking tracking, Media media) {

    public record Security(String jwtSecret, String serviceApiKey, List<String> corsOrigins) {
    }

    public record Auth(boolean exposeDevOtp) {
    }

    public record Aydes(String identityUrl, String organizationUrl, String incidentUrl, String gisUrl,
                        String symbologyUrl, String taskUrl, String routingUrl, String inboxUrl, String smsUrl,
                        String apiKey, int timeoutMs, OutboundMode outboundMode, int syncIntervalSeconds) {
    }

    public enum OutboundMode { DRY_RUN, SEND }

    public record Tasks(Map<String, String> masterSystems) {
    }

    public record Tracking(int historyPerUser) {
    }

    public record Media(String storageDir, String sfuUrl) {
    }
}
