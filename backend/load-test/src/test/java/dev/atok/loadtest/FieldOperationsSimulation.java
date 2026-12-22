package dev.atok.loadtest;

import io.gatling.javaapi.core.ChainBuilder;
import io.gatling.javaapi.core.ScenarioBuilder;
import io.gatling.javaapi.core.Simulation;
import io.gatling.javaapi.http.HttpProtocolBuilder;

import java.time.Duration;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;

import static io.gatling.javaapi.core.CoreDsl.StringBody;
import static io.gatling.javaapi.core.CoreDsl.exec;
import static io.gatling.javaapi.core.CoreDsl.jsonPath;
import static io.gatling.javaapi.core.CoreDsl.rampUsers;
import static io.gatling.javaapi.core.CoreDsl.scenario;
import static io.gatling.javaapi.core.CoreDsl.slo;
import static io.gatling.javaapi.http.HttpDsl.http;
import static io.gatling.javaapi.http.HttpDsl.status;

/**
 * Simulates field personnel and AYM operators against ATOK + the AYDES simulator.
 *
 * <p>Each field user logs in (AYDES authorization + one-time code), pairs a device, then sends a GNSS
 * position every {@code pauseSeconds}, checks its tasks and sometimes messages a colleague. Operators watch
 * the map, run nearest-personnel analysis and read the integration status. All knobs are system properties:
 * users, rampSeconds, iterations, pauseSeconds, operators, baseUrl, p95Ms, maxFailedPct.
 */
public class FieldOperationsSimulation extends Simulation {

    private static final int USERS = Integer.getInteger("users", 10_000);
    private static final int RAMP_SECONDS = Integer.getInteger("rampSeconds", 120);
    private static final int ITERATIONS = Integer.getInteger("iterations", 20);
    private static final int PAUSE_SECONDS = Integer.getInteger("pauseSeconds", 10);
    private static final int OPERATORS = Integer.getInteger("operators", 20);
    private static final String BASE_URL = System.getProperty("baseUrl", "http://localhost:8080");
    private static final int P95_MS = Integer.getInteger("p95Ms", 2_000);
    private static final double MAX_FAILED_PCT = Double.parseDouble(System.getProperty("maxFailedPct", "1.0"));
    private static final String PASSWORD = System.getProperty("password", "Atok.2026!");

    /** Same province centres the simulator spreads personnel around. */
    private static final double[][] CENTRES = {
        {39.9334, 32.8597}, {41.0082, 28.9784}, {38.4237, 27.1428}, {36.2021, 36.1612},
        {37.5858, 36.9371}, {38.3552, 38.3095}, {40.1885, 29.0610}, {41.6344, 32.3375}};

    private final HttpProtocolBuilder protocol = http.baseUrl(BASE_URL)
            .acceptHeader("application/json")
            .contentTypeHeader("application/json")
            .userAgentHeader("atok-load-test");

    private static ChainBuilder login(String platform) {
        return exec(http("auth: login").post("/api/auth/login")
                .body(StringBody("{\"username\":\"#{username}\",\"password\":\"" + PASSWORD
                        + "\",\"deviceId\":\"#{deviceId}\",\"platform\":\"" + platform + "\"}"))
                .check(status().is(200), jsonPath("$.challengeId").saveAs("challengeId"), jsonPath("$.devOtp").saveAs("otp")))
                .exec(http("auth: one-time code").post("/api/auth/otp")
                        .body(StringBody("{\"challengeId\":\"#{challengeId}\",\"code\":\"#{otp}\"}"))
                        .check(status().is(200), jsonPath("$.accessToken").saveAs("token")));
    }

    private final Iterator<Map<String, Object>> fieldFeeder = IntStream.rangeClosed(1, USERS).mapToObj(i -> {
        double[] c = CENTRES[i % CENTRES.length];
        ThreadLocalRandom r = ThreadLocalRandom.current();
        return Map.<String, Object>of("username", "user%05d".formatted(i), "deviceId", "load-device-" + i,
                "lat", c[0] + (r.nextDouble() - 0.5) * 0.16, "lon", c[1] + (r.nextDouble() - 0.5) * 0.16,
                "peerId", "P%06d".formatted(i % USERS + 1));
    }).iterator();

    private final Iterator<Map<String, Object>> operatorFeeder = IntStream.iterate(1, i -> i % 50 + 1)
            .mapToObj(i -> Map.<String, Object>of("username", "op%03d".formatted(i), "deviceId", "load-web-" + i))
            .iterator();

    private final ChainBuilder move = exec(session -> {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        return session.set("lat", session.getDouble("lat") + (r.nextDouble() - 0.5) * 0.0008)
                .set("lon", session.getDouble("lon") + (r.nextDouble() - 0.5) * 0.0008)
                .set("battery", 100 - session.getInt("i"));
    }).exec(http("tracking: send position").post("/api/tracking/locations")
            .header("Authorization", "Bearer #{token}")
            .body(StringBody("{\"points\":[{\"lat\":#{lat},\"lon\":#{lon},\"accuracyM\":6,\"batteryPct\":#{battery},\"source\":\"GNSS\"}]}"))
            .check(status().is(200)));

    private final ChainBuilder message = exec(http("messaging: open conversation").post("/api/conversations/direct")
            .header("Authorization", "Bearer #{token}")
            .body(StringBody("{\"userId\":\"#{peerId}\"}"))
            .check(status().is(200), jsonPath("$.id").saveAs("conversationId"), jsonPath("$.status").saveAs("conversationStatus")))
            .doIf(session -> "ACTIVE".equals(session.getString("conversationStatus"))).then(
                    exec(http("messaging: send").post("/api/conversations/#{conversationId}/messages")
                            .header("Authorization", "Bearer #{token}")
                            .body(StringBody("{\"clientMessageId\":\"#{username}-#{i}\",\"kind\":\"TEXT\",\"body\":\"Durum raporu #{i}\"}"))
                            .check(status().is(200))));

    private final ScenarioBuilder field = scenario("Field personnel")
            .feed(fieldFeeder)
            .exec(login("ANDROID"))
            .exec(http("config: get").get("/api/me/config").header("Authorization", "Bearer #{token}").check(status().is(200)))
            .repeat(ITERATIONS, "i").on(
                    exec(move)
                            .doIf(session -> session.getInt("i") % 5 == 2).then(
                                    exec(http("tasks: mine").get("/api/tasks?mine=true")
                                            .header("Authorization", "Bearer #{token}").check(status().is(200))))
                            .doIf(session -> session.getInt("i") == 3 && ThreadLocalRandom.current().nextDouble() < 0.2)
                            .then(message)
                            .pause(Duration.ofMillis(PAUSE_SECONDS * 800L), Duration.ofMillis(PAUSE_SECONDS * 1200L)));

    private final ScenarioBuilder operators = scenario("AYM operators")
            .feed(operatorFeeder)
            .exec(login("WEB"))
            .repeat(Math.max(1, ITERATIONS * PAUSE_SECONDS / 5), "i").on(
                    exec(http("ops: positions (Ankara bbox)")
                            .get("/api/tracking/positions?minLon=32.7&minLat=39.8&maxLon=33.0&maxLat=40.05&onlineOnly=true")
                            .header("Authorization", "Bearer #{token}").check(status().is(200)))
                            .exec(http("ops: nearest personnel").get("/api/tracking/nearest?lat=39.93&lon=32.86&limit=10")
                                    .header("Authorization", "Bearer #{token}").check(status().is(200)))
                            .doIf(session -> session.getInt("i") % 6 == 0).then(
                                    exec(http("ops: interop status").get("/api/interop/status")
                                            .header("Authorization", "Bearer #{token}").check(status().is(200))))
                            .pause(Duration.ofSeconds(5)));

    {
        setUp(field.injectOpen(rampUsers(USERS).during(Duration.ofSeconds(RAMP_SECONDS))),
                operators.injectOpen(rampUsers(OPERATORS).during(Duration.ofSeconds(30))))
                .protocols(protocol)
                .slos(
                        slo.requests().errorRatio().lte(MAX_FAILED_PCT),
                        slo.requests().responseTime().percentile(95.0).lt(P95_MS));
    }
}
