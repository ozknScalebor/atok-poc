package dev.atok.aydes.sim.data;

import dev.atok.aydes.sim.SimProperties;
import dev.atok.contracts.GeoJsonPoint;
import dev.atok.contracts.inbound.AydesIncident;
import dev.atok.contracts.inbound.AydesInstitution;
import dev.atok.contracts.inbound.AydesInstitution.AydesTeam;
import dev.atok.contracts.inbound.AydesPersonnel;
import dev.atok.contracts.inbound.AydesSymbolSet;
import dev.atok.contracts.inbound.AydesSymbolSet.AydesSymbol;
import dev.atok.contracts.inbound.AydesTask;
import dev.atok.contracts.inbound.PersonnelCategory;
import dev.atok.contracts.inbound.SourceMeta;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Deterministic sample data for every simulated AYDES service. Same seed, same data, so load tests and
 * contract tests are repeatable.
 */
@Component
public class SimDataStore {

    public static final String MAIN_INCIDENT = "TR-2026-EQ-000123";
    public static final String FLOOD_INCIDENT = "TR-2026-FL-000045";

    private static final Instant BASE_TIME = Instant.parse("2026-12-20T08:00:00Z");

    private static final String[] FIRST_NAMES = {
        "Ayşe", "Mehmet", "Fatma", "Mustafa", "Emine", "Ahmet", "Hatice", "Ali", "Zeynep", "Hüseyin",
        "Elif", "Hasan", "Meryem", "İbrahim", "Şerife", "Murat", "Zehra", "Ömer", "Esra", "Yusuf",
        "Büşra", "Emre", "Derya", "Burak", "Selin", "Kemal", "Gizem", "Oğuz", "Ceren", "Serkan"};

    private static final String[] LAST_NAMES = {
        "Yılmaz", "Kaya", "Demir", "Şahin", "Çelik", "Yıldız", "Yıldırım", "Öztürk", "Aydın", "Özdemir",
        "Arslan", "Doğan", "Kılıç", "Aslan", "Çetin", "Kara", "Koç", "Kurt", "Özkan", "Şimşek",
        "Polat", "Korkmaz", "Erdoğan", "Güneş", "Aksoy", "Tekin", "Bulut", "Avcı", "Uçar", "Ateş"};

    /** Province code, name, lon, lat. Field personnel are spread around these centres. */
    private static final Object[][] PROVINCES = {
        {"06", "Ankara", 32.8597, 39.9334}, {"34", "İstanbul", 28.9784, 41.0082},
        {"35", "İzmir", 27.1428, 38.4237}, {"31", "Hatay", 36.1612, 36.2021},
        {"46", "Kahramanmaraş", 36.9371, 37.5858}, {"44", "Malatya", 38.3095, 38.3552},
        {"16", "Bursa", 29.0610, 40.1885}, {"74", "Bartın", 32.3375, 41.6344}};

    private final SimProperties props;
    private final Map<String, AydesInstitution> institutions = new LinkedHashMap<>();
    private final Map<String, AydesPersonnel> personnelById = new LinkedHashMap<>();
    private final Map<String, AydesPersonnel> personnelByUsername = new ConcurrentHashMap<>();
    private final Map<String, GeoJsonPoint> homePositions = new ConcurrentHashMap<>();
    private final Map<String, AydesIncident> incidents = new LinkedHashMap<>();
    private final Map<String, AydesTask> tasks = new ConcurrentHashMap<>();
    private final Map<String, Map<String, Object>> layers = new LinkedHashMap<>();
    private final List<Map<String, Object>> addresses = new ArrayList<>();
    private final AydesSymbolSet symbolSet;
    private final Random random;

    public SimDataStore(SimProperties props) {
        this.props = props;
        this.random = new Random(props.seed());
        createInstitutions();
        createPersonnel();
        createIncidents();
        createTasks();
        createLayers();
        this.symbolSet = createSymbolSet();
    }

    // ---------------------------------------------------------------- queries

    public Optional<AydesPersonnel> personnelByUsername(String username) {
        return Optional.ofNullable(personnelByUsername.get(username));
    }

    public Optional<AydesPersonnel> personnelById(String id) {
        return Optional.ofNullable(personnelById.get(id));
    }

    public List<AydesPersonnel> personnelPage(int page, int size) {
        return personnelById.values().stream().skip((long) page * size).limit(size).toList();
    }

    public int personnelTotal() {
        return personnelById.size();
    }

    public GeoJsonPoint homePosition(String personnelId) {
        return homePositions.get(personnelId);
    }

    public Collection<AydesInstitution> institutions() {
        return institutions.values();
    }

    public Optional<AydesInstitution> institution(String id) {
        return Optional.ofNullable(institutions.get(id));
    }

    public Collection<AydesIncident> incidents() {
        return incidents.values();
    }

    public List<AydesTask> tasksUpdatedSince(Instant since) {
        return tasks.values().stream()
                .filter(t -> since == null || t.meta().updatedAt().isAfter(since))
                .sorted((a, b) -> a.taskId().compareTo(b.taskId()))
                .toList();
    }

    public AydesSymbolSet symbolSet() {
        return symbolSet;
    }

    public Map<String, Map<String, Object>> layers() {
        return layers;
    }

    public List<Map<String, Object>> addresses() {
        return addresses;
    }

    public String defaultPassword() {
        return props.defaultPassword();
    }

    /** Advances one task's status, as if an AYDES user changed it. Returns the changed task. */
    public synchronized AydesTask churnTask(Instant now) {
        List<AydesTask> list = tasksUpdatedSince(null);
        AydesTask t = list.get(random.nextInt(list.size()));
        String next = switch (t.status()) {
            case "NEW" -> "ASSIGNED";
            case "ASSIGNED" -> "IN_PROGRESS";
            case "IN_PROGRESS" -> "DONE";
            default -> t.status();
        };
        AydesTask changed = new AydesTask(t.taskId(), t.commonIncidentId(), t.taskType(), t.title(), t.description(),
                next, t.assigneeTeamId(), t.location(),
                SourceMeta.aydes(t.taskId(), t.meta().sourceVersion() + 1, now));
        tasks.put(changed.taskId(), changed);
        return changed;
    }

    // ---------------------------------------------------------------- generation

    private void createInstitutions() {
        SourceMeta m;
        for (Object[] p : PROVINCES) {
            String id = "INST-AFAD-" + p[0];
            m = SourceMeta.aydes(id, 1, BASE_TIME);
            institutions.put(id, new AydesInstitution(id, "AFAD " + p[1] + " İl Müdürlüğü", "AFAD", "GRP-AFAD", true,
                    teams(id, 6, "Arama Kurtarma Ekibi"), m));
        }
        addGroup("NGO", "Örnek Arama Kurtarma Derneği", "NGO", "GRP-NGO", 5, true);
        addGroup("ACC", "Akredite Sağlık Ekibi", "ACCREDITED", "GRP-ACC", 2, true);
        addGroup("VOL", "Gönüllü Destek Ağı", "VOLUNTEER", "GRP-VOL", 2, true);
        addGroup("INTL", "Uluslararası USAR Ekibi", "FOREIGN", "GRP-INTL", 2, false);
    }

    private void addGroup(String code, String name, String type, String group, int count, boolean verified) {
        for (int i = 1; i <= count; i++) {
            String id = "INST-" + code + "-" + i;
            institutions.put(id, new AydesInstitution(id, name + " " + i, type, group, verified || i == 1,
                    teams(id, 4, "Ekip"), SourceMeta.aydes(id, 1, BASE_TIME)));
        }
    }

    private static List<AydesTeam> teams(String institutionId, int count, String prefix) {
        List<AydesTeam> list = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            list.add(new AydesTeam(institutionId.replace("INST-", "TEAM-") + "-" + i, prefix + " " + i));
        }
        return list;
    }

    private void createPersonnel() {
        List<AydesInstitution> all = new ArrayList<>(institutions.values());
        for (int i = 1; i <= props.personnelCount(); i++) {
            AydesInstitution inst = pickInstitution(all);
            PersonnelCategory category = categoryOf(inst.type());
            int provinceIndex = inst.type().equals("AFAD")
                    ? List.of(PROVINCES).indexOf(provinceOf(inst.institutionId()))
                    : random.nextInt(PROVINCES.length);
            Object[] province = PROVINCES[Math.max(provinceIndex, 0)];
            AydesTeam team = inst.teams().get(random.nextInt(inst.teams().size()));
            String id = "P%06d".formatted(i);
            String username = "user%05d".formatted(i);
            String callSign = "%s-%04d".formatted(((String) province[1]).substring(0, 3).toUpperCase(java.util.Locale.ROOT)
                    .replace('İ', 'I').replace('Ş', 'S'), i % 10000);
            add(new AydesPersonnel(id, username, name(), callSign, category, inst.institutionId(), team.teamId(),
                    "+90555%07d".formatted(i), List.of("FIELD_PERSONNEL"), true, SourceMeta.aydes(id, 1, BASE_TIME)),
                    jitter((double) province[2], (double) province[3], 0.08));
        }
        for (int i = 1; i <= props.operatorCount(); i++) {
            String id = "P%06d".formatted(800000 + i);
            add(new AydesPersonnel(id, "op%03d".formatted(i), name(), "AYM-%03d".formatted(i),
                    PersonnelCategory.AFAD_STAFF, "INST-AFAD-06", "TEAM-AFAD-06-1", "+90532%07d".formatted(i),
                    List.of("AYM_OPERATOR"), true, SourceMeta.aydes(id, 1, BASE_TIME)), GeoJsonPoint.of(32.8597, 39.9334));
        }
        demo("P900001", "aym.admin", "AYM Yöneticisi", "AYM-ADMIN", PersonnelCategory.AFAD_STAFF, "INST-AFAD-06",
                List.of("AYM_ADMIN", "AYM_OPERATOR"), true);
        demo("P900002", "aym.operator", "AYM Operatörü", "AYM-OPS", PersonnelCategory.AFAD_STAFF, "INST-AFAD-06",
                List.of("AYM_OPERATOR"), true);
        demo("P900003", "field.afad", "Saha Personeli AFAD", "ANK-AFAD", PersonnelCategory.AFAD_STAFF, "INST-AFAD-06",
                List.of("FIELD_PERSONNEL"), true);
        demo("P900004", "field.ngo", "Saha Gönüllüsü STK", "ANK-STK", PersonnelCategory.NGO, "INST-NGO-1",
                List.of("FIELD_PERSONNEL"), true);
        demo("P900005", "field.intl", "International Rescuer", "INTL-01", PersonnelCategory.FOREIGN, "INST-INTL-1",
                List.of("FIELD_PERSONNEL"), true);
        demo("P900006", "inactive.user", "Pasif Kullanıcı", "PASIF", PersonnelCategory.VOLUNTEER, "INST-VOL-1",
                List.of("FIELD_PERSONNEL"), false);
    }

    private void demo(String id, String username, String name, String callSign, PersonnelCategory category,
                      String institutionId, List<String> roles, boolean active) {
        AydesInstitution inst = institutions.get(institutionId);
        add(new AydesPersonnel(id, username, name, callSign, category, institutionId, inst.teams().getFirst().teamId(),
                "+90530" + id.substring(1), roles, active, SourceMeta.aydes(id, 1, BASE_TIME)),
                jitter(32.8597, 39.9334, 0.02));
    }

    private void add(AydesPersonnel p, GeoJsonPoint home) {
        personnelById.put(p.personnelId(), p);
        personnelByUsername.put(p.username(), p);
        homePositions.put(p.personnelId(), home);
    }

    private AydesInstitution pickInstitution(List<AydesInstitution> all) {
        double r = random.nextDouble();
        String type = r < 0.40 ? "AFAD" : r < 0.70 ? "NGO" : r < 0.80 ? "ACCREDITED" : r < 0.95 ? "VOLUNTEER" : "FOREIGN";
        List<AydesInstitution> candidates = all.stream().filter(i -> i.type().equals(type)).toList();
        return candidates.get(random.nextInt(candidates.size()));
    }

    private static Object[] provinceOf(String institutionId) {
        for (Object[] p : PROVINCES) {
            if (institutionId.endsWith("-" + p[0])) {
                return p;
            }
        }
        return PROVINCES[0];
    }

    private static PersonnelCategory categoryOf(String institutionType) {
        return switch (institutionType) {
            case "AFAD", "PUBLIC" -> PersonnelCategory.AFAD_STAFF;
            case "NGO" -> PersonnelCategory.NGO;
            case "ACCREDITED" -> PersonnelCategory.ACCREDITED;
            case "VOLUNTEER" -> PersonnelCategory.VOLUNTEER;
            default -> PersonnelCategory.FOREIGN;
        };
    }

    private String name() {
        return FIRST_NAMES[random.nextInt(FIRST_NAMES.length)] + " " + LAST_NAMES[random.nextInt(LAST_NAMES.length)];
    }

    private GeoJsonPoint jitter(double lon, double lat, double spread) {
        return GeoJsonPoint.of(round(lon + (random.nextDouble() - 0.5) * 2 * spread),
                round(lat + (random.nextDouble() - 0.5) * 2 * spread));
    }

    private static double round(double v) {
        return Math.round(v * 1_000_000d) / 1_000_000d;
    }

    private void createIncidents() {
        incidents.put(MAIN_INCIDENT, new AydesIncident(MAIN_INCIDENT, "Tatbikat: Ankara Depremi", "EXERCISE", "ACTIVE",
                Instant.parse("2026-12-22T06:00:00Z"), GeoJsonPoint.of(32.8597, 39.9334), List.of("Ankara"),
                SourceMeta.aydes(MAIN_INCIDENT, 2, BASE_TIME)));
        incidents.put(FLOOD_INCIDENT, new AydesIncident(FLOOD_INCIDENT, "Batı Karadeniz Sel Olayı", "FLOOD", "ACTIVE",
                Instant.parse("2026-12-21T14:30:00Z"), GeoJsonPoint.of(32.3375, 41.6344), List.of("Bartın", "Zonguldak"),
                SourceMeta.aydes(FLOOD_INCIDENT, 1, BASE_TIME)));
        incidents.put("TR-2025-FR-000310", new AydesIncident("TR-2025-FR-000310", "Orman Yangını (kapandı)", "FIRE",
                "CLOSED", Instant.parse("2025-08-02T11:00:00Z"), GeoJsonPoint.of(27.1428, 38.4237), List.of("İzmir"),
                SourceMeta.aydes("TR-2025-FR-000310", 5, BASE_TIME)));
    }

    private void createTasks() {
        String[] types = {"DAMAGE_ASSESSMENT", "LOGISTICS"};
        String[] titles = {"Okul binası hasar tespiti", "Toplanma alanına su sevki", "Köprü hasar tespiti",
            "Çadır kent malzeme dağıtımı", "Hastane binası ön inceleme"};
        for (int i = 1; i <= 30; i++) {
            String id = "AYDES-T-%04d".formatted(i);
            tasks.put(id, new AydesTask(id, MAIN_INCIDENT, types[i % types.length], titles[i % titles.length] + " #" + i,
                    null, "NEW", "TEAM-AFAD-06-" + (1 + i % 6), jitter(32.8597, 39.9334, 0.06),
                    SourceMeta.aydes(id, 1, BASE_TIME)));
        }
    }

    private void createLayers() {
        layers.put("assembly-areas", pointLayer("Toplanma Alanı", 60, Map.of("capacity", 1500)));
        layers.put("shelters", pointLayer("Barınma Alanı", 20, Map.of("capacity", 800)));
        layers.put("depots", pointLayer("Lojistik Depo", 10, Map.of("stockLevel", "MEDIUM")));
        layers.put("active-faults", faults());
        layers.put("risk-zones", riskZones());
        for (int i = 1; i <= 200; i++) {
            Object[] p = PROVINCES[i % PROVINCES.length];
            GeoJsonPoint pt = jitter((double) p[2], (double) p[3], 0.05);
            addresses.add(Map.of("id", "ADR-" + i, "label", "%s Mahallesi %d. Sokak No:%d, %s".formatted(
                    LAST_NAMES[i % LAST_NAMES.length], 1 + i % 40, 1 + i % 120, p[1]), "point", pt));
        }
    }

    private Map<String, Object> pointLayer(String name, int count, Map<String, Object> extra) {
        List<Map<String, Object>> features = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            Object[] p = PROVINCES[i % PROVINCES.length];
            Map<String, Object> props = new LinkedHashMap<>(extra);
            props.put("name", name + " " + i);
            props.put("province", p[1]);
            features.add(feature(name.substring(0, 2).toUpperCase(java.util.Locale.ROOT) + "-" + i,
                    jitter((double) p[2], (double) p[3], 0.07), props));
        }
        return featureCollection(features);
    }

    private Map<String, Object> faults() {
        List<Map<String, Object>> features = new ArrayList<>();
        double[][][] lines = {
            {{29.0, 40.75}, {30.0, 40.72}, {31.0, 40.80}, {32.0, 40.90}, {33.0, 40.95}},
            {{36.0, 36.4}, {36.5, 37.0}, {37.0, 37.5}, {37.8, 38.0}, {38.5, 38.4}},
            {{26.8, 38.3}, {27.3, 38.4}, {27.8, 38.5}}};
        for (int i = 0; i < lines.length; i++) {
            List<List<Double>> coords = new ArrayList<>();
            for (double[] c : lines[i]) {
                coords.add(List.of(c[0], c[1]));
            }
            features.add(Map.of("type", "Feature", "id", "FAULT-" + (i + 1),
                    "geometry", Map.of("type", "LineString", "coordinates", coords),
                    "properties", Map.of("name", "Örnek fay segmenti " + (i + 1), "sample", true)));
        }
        return featureCollection(features);
    }

    private Map<String, Object> riskZones() {
        List<Map<String, Object>> features = new ArrayList<>();
        int i = 0;
        for (Object[] p : PROVINCES) {
            double lon = (double) p[2];
            double lat = (double) p[3];
            double d = 0.03;
            List<List<Double>> ring = List.of(List.of(lon - d, lat - d), List.of(lon + d, lat - d),
                    List.of(lon + d, lat + d), List.of(lon - d, lat + d), List.of(lon - d, lat - d));
            features.add(Map.of("type", "Feature", "id", "RISK-" + (++i),
                    "geometry", Map.of("type", "Polygon", "coordinates", List.of(ring)),
                    "properties", Map.of("name", p[1] + " yüksek risk bölgesi", "level", i % 2 == 0 ? "HIGH" : "MEDIUM")));
        }
        return featureCollection(features);
    }

    private static Map<String, Object> feature(String id, GeoJsonPoint point, Map<String, Object> props) {
        return Map.of("type", "Feature", "id", id, "geometry", Map.of("type", "Point", "coordinates", point.coordinates()),
                "properties", props);
    }

    private static Map<String, Object> featureCollection(List<Map<String, Object>> features) {
        return Map.of("type", "FeatureCollection", "features", features,
                "timeStamp", BASE_TIME.truncatedTo(ChronoUnit.SECONDS).toString(), "numberReturned", features.size());
    }

    private static AydesSymbolSet createSymbolSet() {
        Object[][] s = {
            {"COLLAPSED_BUILDING", "Yıkılmış bina", "Collapsed building", "DAMAGE", "#B71C1C", "square", "YB"},
            {"DAMAGED_BUILDING", "Hasarlı bina", "Damaged building", "DAMAGE", "#E65100", "square", "HB"},
            {"FIRE", "Yangın", "Fire", "HAZARD", "#D84315", "triangle", "Y"},
            {"FLOOD", "Su baskını", "Flood", "HAZARD", "#1565C0", "triangle", "S"},
            {"GAS_LEAK", "Gaz kaçağı", "Gas leak", "HAZARD", "#F9A825", "triangle", "G"},
            {"LANDSLIDE", "Heyelan", "Landslide", "HAZARD", "#6D4C41", "triangle", "H"},
            {"INJURED", "Yaralı", "Injured", "PEOPLE", "#C62828", "circle", "+"},
            {"TRAPPED", "Enkaz altında", "Trapped person", "PEOPLE", "#880E4F", "circle", "E"},
            {"CASUALTY", "Vefat", "Casualty", "PEOPLE", "#212121", "circle", "V"},
            {"ROAD_BLOCKED", "Kapalı yol", "Road blocked", "INFRA", "#424242", "cross", "X"},
            {"BRIDGE_DAMAGED", "Hasarlı köprü", "Damaged bridge", "INFRA", "#5D4037", "cross", "K"},
            {"POWER_OUTAGE", "Elektrik kesintisi", "Power outage", "INFRA", "#FBC02D", "diamond", "E"},
            {"ASSEMBLY_AREA", "Toplanma alanı", "Assembly area", "FACILITY", "#2E7D32", "square", "T"},
            {"FIELD_HOSPITAL", "Sahra hastanesi", "Field hospital", "FACILITY", "#C62828", "square", "SH"},
            {"COMMAND_POST", "Komuta noktası", "Command post", "FACILITY", "#283593", "star", "K"},
            {"HELIPAD", "Helikopter pisti", "Helipad", "FACILITY", "#37474F", "circle", "H"},
            {"WATER_POINT", "Su dağıtım", "Water point", "LOGISTICS", "#0277BD", "diamond", "SU"},
            {"FOOD_DISTRIBUTION", "Gıda dağıtım", "Food distribution", "LOGISTICS", "#558B2F", "diamond", "GD"},
            {"TENT_CITY", "Çadır kent", "Tent city", "LOGISTICS", "#00695C", "square", "ÇK"},
            {"SEARCH_TEAM", "Arama kurtarma ekibi", "Search and rescue team", "TEAM", "#E65100", "star", "AK"}};
        List<AydesSymbol> list = new ArrayList<>();
        for (Object[] r : s) {
            list.add(new AydesSymbol((String) r[0], (String) r[1], (String) r[2], (String) r[3], (String) r[4],
                    (String) r[5], (String) r[6]));
        }
        return new AydesSymbolSet("AFAD-EMERGENCY", "2026.1", List.copyOf(list));
    }
}
