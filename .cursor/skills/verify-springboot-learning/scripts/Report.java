import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Report {
    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            System.err.println("usage: java Report.java OUT_DIR POLICY_JSON");
            System.exit(2);
        }
        Path out = Path.of(args[0]);
        boolean strict = readStrict(Path.of(args[1]));
        Map<String, String> meta = readMeta(out.resolve("meta.properties"));
        List<String> commands = readLines(out.resolve("commands.txt"));
        List<Map<String, String>> checks = new ArrayList<>();
        Path ndjson = out.resolve("checks.ndjson");
        if (Files.exists(ndjson)) {
            for (String line : Files.readAllLines(ndjson, StandardCharsets.UTF_8)) {
                if (!line.isBlank()) {
                    checks.add(parseObject(line));
                }
            }
        }
        for (Map<String, String> check : checks) {
            if (strict && "known_gap".equals(check.get("result"))) {
                check.put("result", "fail");
                String note = check.getOrDefault("note", "");
                check.put("note", note.isEmpty() ? "known_gap with strict" : note + "; known_gap with strict");
            }
        }
        int pass = count(checks, "pass");
        int fail = count(checks, "fail");
        int knownGap = count(checks, "known_gap");
        int skipped = count(checks, "skipped");
        String verdict = fail > 0 ? "fail" : (skipped > 0 ? "incomplete" : "pass");

        writeSummary(out.resolve("summary.json"), meta, commands, checks, pass, fail, knownGap, skipped, verdict);
        writeTsv(out.resolve("checks.tsv"), checks);
        writeReport(out.resolve("report.md"), meta, checks, verdict);
        System.out.print(fail > 0 ? "1" : "0");
    }

    private static boolean readStrict(Path policy) throws IOException {
        String text = Files.readString(policy);
        Matcher matcher = Pattern.compile("\"strict\"\\s*:\\s*(true|false)").matcher(text);
        return matcher.find() && "true".equals(matcher.group(1));
    }

    private static Map<String, String> readMeta(Path path) throws IOException {
        Map<String, String> meta = new LinkedHashMap<>();
        if (!Files.exists(path)) {
            return meta;
        }
        for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
            int eq = line.indexOf('=');
            if (eq > 0) {
                meta.put(line.substring(0, eq), line.substring(eq + 1));
            }
        }
        return meta;
    }

    private static List<String> readLines(Path path) throws IOException {
        if (!Files.exists(path)) {
            return List.of();
        }
        List<String> lines = new ArrayList<>();
        for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
            if (!line.isEmpty()) {
                lines.add(line);
            }
        }
        return lines;
    }

    private static int count(List<Map<String, String>> checks, String result) {
        int n = 0;
        for (Map<String, String> check : checks) {
            if (result.equals(check.get("result"))) {
                n++;
            }
        }
        return n;
    }

    private static void writeSummary(Path path, Map<String, String> meta, List<String> commands,
            List<Map<String, String>> checks, int pass, int fail, int knownGap, int skipped, String verdict)
            throws IOException {
        StringBuilder json = new StringBuilder();
        json.append("{\n");
        field(json, "sha", meta.getOrDefault("sha", ""), true);
        json.append("  \"dirty\": ").append("true".equals(meta.get("dirty"))).append(",\n");
        field(json, "startedAt", meta.getOrDefault("startedAt", ""), true);
        json.append("  \"commands\": ");
        writeArray(json, commands);
        json.append(",\n  \"checks\": [\n");
        for (int i = 0; i < checks.size(); i++) {
            Map<String, String> check = checks.get(i);
            json.append("    {");
            json.append("\"id\":").append(quote(check.getOrDefault("id", "")));
            json.append(",\"result\":").append(quote(check.getOrDefault("result", "")));
            json.append(",\"expected\":").append(quote(check.getOrDefault("expected", "")));
            json.append(",\"actual\":").append(quote(check.getOrDefault("actual", "")));
            json.append(",\"evidence\":").append(quote(check.getOrDefault("evidence", "")));
            json.append(",\"note\":").append(quote(check.getOrDefault("note", "")));
            json.append("}");
            if (i + 1 < checks.size()) {
                json.append(",");
            }
            json.append("\n");
        }
        json.append("  ],\n");
        json.append("  \"counts\": {\"pass\": ").append(pass)
                .append(", \"fail\": ").append(fail)
                .append(", \"known_gap\": ").append(knownGap)
                .append(", \"skipped\": ").append(skipped)
                .append("},\n");
        field(json, "verdict", verdict, false);
        json.append("}\n");
        Files.writeString(path, json.toString(), StandardCharsets.UTF_8);
    }

    private static void field(StringBuilder json, String key, String value, boolean comma) {
        json.append("  \"").append(key).append("\": ").append(quote(value));
        if (comma) {
            json.append(",");
        }
        json.append("\n");
    }

    private static void writeArray(StringBuilder json, List<String> values) {
        json.append("[");
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                json.append(", ");
            }
            json.append(quote(values.get(i)));
        }
        json.append("]");
    }

    private static void writeTsv(Path path, List<Map<String, String>> checks) throws IOException {
        StringBuilder tsv = new StringBuilder();
        for (Map<String, String> check : checks) {
            tsv.append(cell(check, "id")).append('\t')
                    .append(cell(check, "result")).append('\t')
                    .append(cell(check, "expected")).append('\t')
                    .append(cell(check, "actual")).append('\t')
                    .append(cell(check, "evidence")).append('\t')
                    .append(cell(check, "note")).append('\t')
                    .append(cell(check, "how")).append('\t')
                    .append(cell(check, "number")).append('\n');
        }
        Files.writeString(path, tsv.toString(), StandardCharsets.UTF_8);
    }

    private static String cell(Map<String, String> check, String key) {
        return check.getOrDefault(key, "").replace("\t", " ").replace("\n", " ").replace("\r", " ");
    }

    private static void writeReport(Path path, Map<String, String> meta, List<Map<String, String>> checks,
            String verdict) throws IOException {
        StringBuilder md = new StringBuilder();
        md.append("SHA: ").append(meta.getOrDefault("sha", "")).append("\n\n");
        md.append("Verdict: ").append(verdict).append("\n\n");
        md.append("| ID | 内容 | 合否 | 確認方法 | 数値 | 証拠 |\n");
        md.append("| --- | --- | --- | --- | --- | --- |\n");
        for (Map<String, String> check : checks) {
            md.append("| ")
                    .append(mdCell(check.getOrDefault("id", ""))).append(" | ")
                    .append(mdCell(check.getOrDefault("detail", ""))).append(" | ")
                    .append(mdCell(check.getOrDefault("result", ""))).append(" | ")
                    .append(mdCell(check.getOrDefault("how", ""))).append(" | ")
                    .append(mdCell(check.getOrDefault("number", ""))).append(" | ")
                    .append(mdCell(check.getOrDefault("evidence", ""))).append(" |\n");
        }
        md.append("\n## known_gap\n\n");
        appendReasons(md, checks, "known_gap");
        md.append("\n## skipped\n\n");
        appendReasons(md, checks, "skipped");
        Files.writeString(path, md.toString(), StandardCharsets.UTF_8);
    }

    private static void appendReasons(StringBuilder md, List<Map<String, String>> checks, String result) {
        boolean any = false;
        for (Map<String, String> check : checks) {
            if (!result.equals(check.get("result"))) {
                continue;
            }
            any = true;
            String note = check.getOrDefault("note", "");
            md.append("- ").append(check.getOrDefault("id", "")).append(": ")
                    .append(note.isEmpty() ? result : note).append("\n");
        }
        if (!any) {
            md.append("なし\n");
        }
    }

    private static String mdCell(String value) {
        return value.replace("|", "/").replace("\n", " ").replace("\r", " ");
    }

    private static Map<String, String> parseObject(String line) {
        Map<String, String> values = new LinkedHashMap<>();
        int i = 0;
        while (i < line.length()) {
            int keyStart = line.indexOf('"', i);
            if (keyStart < 0) {
                break;
            }
            int keyEnd = endString(line, keyStart);
            String key = unescape(line.substring(keyStart + 1, keyEnd));
            int colon = line.indexOf(':', keyEnd);
            int valueStart = line.indexOf('"', colon);
            int valueEnd = endString(line, valueStart);
            values.put(key, unescape(line.substring(valueStart + 1, valueEnd)));
            i = valueEnd + 1;
        }
        return values;
    }

    private static int endString(String line, int openQuote) {
        for (int i = openQuote + 1; i < line.length(); i++) {
            if (line.charAt(i) == '\\') {
                i++;
                continue;
            }
            if (line.charAt(i) == '"') {
                return i;
            }
        }
        throw new IllegalArgumentException("unterminated string");
    }

    private static String unescape(String value) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c != '\\' || i + 1 >= value.length()) {
                out.append(c);
                continue;
            }
            char n = value.charAt(++i);
            switch (n) {
                case 'n' -> out.append('\n');
                case 'r' -> out.append('\r');
                case 't' -> out.append('\t');
                default -> out.append(n);
            }
        }
        return out.toString();
    }

    private static String quote(String value) {
        StringBuilder out = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\' -> out.append("\\\\");
                case '"' -> out.append("\\\"");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> out.append(c);
            }
        }
        out.append('"');
        return out.toString();
    }
}
