package com.bababoyi.ctrebuild.service;

import com.bababoyi.ctrebuild.config.CtProperties;
import com.bababoyi.ctrebuild.model.CaseDetail;
import com.bababoyi.ctrebuild.model.CaseSummary;
import com.bababoyi.ctrebuild.model.LabelVote;
import com.bababoyi.ctrebuild.model.PageResponse;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class Cq500CatalogService {
    private static final Pattern CASE_PATTERN = Pattern.compile("CQ500CT(\\d+)");
    private static final List<String> LABEL_FIELDS = List.of(
        "ICH", "IPH", "IVH", "SDH", "EDH", "SAH", "CalvarialFracture", "MassEffect", "MidlineShift"
    );
    private static final List<String> READ_FIELDS = List.of(
        "ICH", "IPH", "IVH", "SDH", "EDH", "SAH", "BleedLocation-Left", "BleedLocation-Right",
        "ChronicBleed", "Fracture", "CalvarialFracture", "OtherFracture", "MassEffect", "MidlineShift"
    );
    private static final List<String> PREFERRED_SEQUENCES = List.of(
        "CT Plain", "CT PLAIN THIN", "CT 4cc sec 150cc D3D on", "CT 4cc sec 150cc D3D on-2", "CT 4cc sec 150cc D3D on-3"
    );
    private static final Map<String, String> LABEL_CN = Map.ofEntries(
        Map.entry("ICH", "颅内出血"),
        Map.entry("IPH", "脑实质出血"),
        Map.entry("IVH", "脑室内出血"),
        Map.entry("SDH", "硬膜下血肿"),
        Map.entry("EDH", "硬膜外血肿"),
        Map.entry("SAH", "蛛网膜下腔出血"),
        Map.entry("BleedLocation-Left", "左侧出血"),
        Map.entry("BleedLocation-Right", "右侧出血"),
        Map.entry("ChronicBleed", "慢性出血"),
        Map.entry("Fracture", "颅骨骨折"),
        Map.entry("CalvarialFracture", "颅盖骨骨折"),
        Map.entry("OtherFracture", "其他骨折"),
        Map.entry("MassEffect", "占位效应"),
        Map.entry("MidlineShift", "中线移位")
    );

    private final CtProperties properties;

    public Cq500CatalogService(CtProperties properties) {
        this.properties = properties;
    }

    public Path dataRoot() {
        return Path.of(properties.getDataRoot()).toAbsolutePath().normalize();
    }

    public Path pythonDataRoot() {
        return Path.of(properties.getPythonDataRoot()).toAbsolutePath().normalize();
    }

    public Path cq500Root() {
        return dataRoot().resolve("CQ500").resolve("CQ500_orig");
    }

    public Path artifactRoot() {
        return dataRoot().resolve("CT artifact annotation").resolve("output");
    }

    public Path pythonArtifactRoot() {
        return pythonDataRoot().resolve("CT artifact annotation").resolve("output");
    }

    private String toPythonPath(Path path) {
        Path normalized = path.toAbsolutePath().normalize();
        Path root = dataRoot();
        if (normalized.startsWith(root)) {
            return pythonDataRoot().resolve(root.relativize(normalized)).normalize().toString();
        }
        return normalized.toString();
    }

    public PageResponse<CaseSummary> listCases(String keyword, int page, int size) {
        List<CaseSummary> all = discoverCases().stream()
            .filter(item -> matches(item, keyword))
            .toList();
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(size, 200));
        int from = Math.min((safePage - 1) * safeSize, all.size());
        int to = Math.min(from + safeSize, all.size());
        return new PageResponse<>(all.subList(from, to), safePage, safeSize, all.size());
    }

    public Optional<CaseDetail> getCase(String caseId) {
        Optional<CaseSummary> summary = discoverCases().stream()
            .filter(item -> item.id().equals(caseId))
            .findFirst();
        if (summary.isEmpty()) {
            return Optional.empty();
        }
        CaseSummary item = summary.get();
        Map<String, String> read = readTable("reads.csv").getOrDefault(item.id(), Map.of());
        Map<String, String> probability = readTable("prediction_probabilities.csv").getOrDefault(item.id(), Map.of());
        String preferred = "";
        if (!item.sequences().isEmpty()) {
            String sequence = item.sequences().contains("CT Plain") ? "CT Plain" : item.sequences().get(0);
            preferred = Path.of(item.path()).resolve("Unknown Study").resolve(sequence).toString();
        }
        String artifactMaskPath = pythonArtifactRoot().resolve(item.id()).resolve("artifact_mask.nii.gz").toString();
        String artifactScanPath = artifactRoot().resolve(item.id()).resolve("artifact_mask.nii.gz").toString();
        return Optional.of(new CaseDetail(
            item.id(),
            item.number(),
            item.folder(),
            item.path(),
            item.category(),
            item.sequences(),
            preferred,
            read,
            probability,
            item.probabilities(),
            item.consensus(),
            artifactMaskPath,
            Files.exists(Path.of(artifactScanPath))
        ));
    }

    private boolean matches(CaseSummary item, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return true;
        }
        String term = keyword.toLowerCase(Locale.ROOT).trim();
        return item.id().toLowerCase(Locale.ROOT).contains(term)
            || item.folder().toLowerCase(Locale.ROOT).contains(term)
            || item.summary().toLowerCase(Locale.ROOT).contains(term)
            || item.category().toLowerCase(Locale.ROOT).contains(term);
    }

    private List<CaseSummary> discoverCases() {
        Map<String, Map<String, String>> reads = readTable("reads.csv");
        Map<String, Map<String, String>> probabilities = readTable("prediction_probabilities.csv");
        Path root = cq500Root();
        if (!Files.isDirectory(root)) {
            return List.of();
        }

        try (var stream = Files.list(root)) {
            return stream
                .filter(Files::isDirectory)
                .map(this::toCaseSummary)
                .flatMap(Optional::stream)
                .map(item -> enrich(item, reads.get(item.id()), probabilities.get(item.id())))
                .sorted(Comparator.comparingInt(CaseSummary::number))
                .toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    private Optional<CaseSummary> toCaseSummary(Path path) {
        Matcher matcher = CASE_PATTERN.matcher(path.getFileName().toString());
        if (!matcher.find()) {
            return Optional.empty();
        }
        int number = Integer.parseInt(matcher.group(1));
        String id = "CQ500-CT-" + number;
        List<String> sequences = sequences(path);
        return Optional.of(new CaseSummary(id, number, path.getFileName().toString(), toPythonPath(path), "-", "", sequences, Map.of(), List.of(), false));
    }

    private CaseSummary enrich(CaseSummary item, Map<String, String> readRow, Map<String, String> probRow) {
        String category = value(readRow, "Category");
        if (category.isBlank()) {
            category = value(probRow, "Category_New");
        }
        if (category.isBlank()) {
            category = "-";
        }
        List<LabelVote> votes = buildVotes(readRow);
        Map<String, Double> probabilities = buildProbabilities(probRow);
        String summary = summary(item.id(), category, votes, probabilities);
        boolean hasMask = Files.exists(artifactRoot().resolve(item.id()).resolve("artifact_mask.nii.gz"));
        return new CaseSummary(item.id(), item.number(), item.folder(), item.path(), category, summary, item.sequences(), probabilities, votes, hasMask);
    }

    private List<String> sequences(Path casePath) {
        Path studyDir = casePath.resolve("Unknown Study");
        if (!Files.isDirectory(studyDir)) {
            return List.of();
        }
        try (var stream = Files.list(studyDir)) {
            return stream
                .filter(Files::isDirectory)
                .map(p -> p.getFileName().toString())
                .sorted((left, right) -> {
                    int li = PREFERRED_SEQUENCES.indexOf(left);
                    int ri = PREFERRED_SEQUENCES.indexOf(right);
                    li = li < 0 ? 99 : li;
                    ri = ri < 0 ? 99 : ri;
                    int cmp = Integer.compare(li, ri);
                    return cmp != 0 ? cmp : left.compareTo(right);
                })
                .toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    private Map<String, Map<String, String>> readTable(String fileName) {
        Path csv = cq500Root().resolve(fileName);
        if (!Files.exists(csv)) {
            return Map.of();
        }
        Map<String, Map<String, String>> rows = new HashMap<>();
        try (Reader reader = Files.newBufferedReader(csv, StandardCharsets.UTF_8);
             CSVParser parser = CSVFormat.DEFAULT.builder()
                 .setHeader()
                 .setSkipHeaderRecord(true)
                 .setIgnoreSurroundingSpaces(true)
                 .build()
                 .parse(reader)) {
            for (CSVRecord record : parser) {
                Map<String, String> row = new LinkedHashMap<>();
                parser.getHeaderNames().forEach(header -> row.put(stripBom(header), record.get(header)));
                String name = row.get("name");
                if (name != null && !name.isBlank()) {
                    rows.put(name, row);
                }
            }
        } catch (IOException e) {
            return Map.of();
        }
        return rows;
    }

    private List<LabelVote> buildVotes(Map<String, String> readRow) {
        if (readRow == null || readRow.isEmpty()) {
            return List.of();
        }
        List<LabelVote> votes = new ArrayList<>();
        for (String field : READ_FIELDS) {
            int positive = 0;
            int total = 0;
            for (String reader : List.of("R1", "R2", "R3")) {
                String value = readRow.getOrDefault(reader + ":" + field, "");
                if ("0".equals(value) || "1".equals(value)) {
                    total++;
                    positive += Integer.parseInt(value);
                }
            }
            if (total > 0) {
                votes.add(new LabelVote(field, LABEL_CN.getOrDefault(field, field), positive, total, positive >= 2));
            }
        }
        return votes;
    }

    private Map<String, Double> buildProbabilities(Map<String, String> probRow) {
        if (probRow == null || probRow.isEmpty()) {
            return Map.of();
        }
        Map<String, Double> probabilities = new LinkedHashMap<>();
        for (String field : LABEL_FIELDS) {
            String value = probRow.getOrDefault(field, "");
            try {
                probabilities.put(field, Double.parseDouble(value));
            } catch (NumberFormatException ignored) {
                probabilities.put(field, 0.0);
            }
        }
        return probabilities;
    }

    private String summary(String id, String category, List<LabelVote> votes, Map<String, Double> probabilities) {
        List<String> positive = votes.stream()
            .filter(LabelVote::positive)
            .map(LabelVote::field)
            .filter(LABEL_FIELDS::contains)
            .collect(Collectors.toCollection(ArrayList::new));
        if (positive.isEmpty()) {
            probabilities.forEach((field, value) -> {
                if (LABEL_FIELDS.contains(field) && value >= 0.5) {
                    positive.add(field);
                }
            });
        }
        String label = positive.isEmpty() ? "阴性/低风险" : "阳性: " + String.join(", ", positive.stream().limit(4).toList());
        if (positive.size() > 4) {
            label += "...";
        }
        return id + " | " + category + " | " + label;
    }

    private String value(Map<String, String> row, String key) {
        if (row == null) {
            return "";
        }
        return row.getOrDefault(key, "");
    }

    private String stripBom(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        return value.charAt(0) == '\uFEFF' ? value.substring(1) : value;
    }
}
