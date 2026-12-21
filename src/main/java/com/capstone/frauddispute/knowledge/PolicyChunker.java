package com.capstone.frauddispute.knowledge;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class PolicyChunker {

    private static final Pattern HEADING = Pattern.compile("^##\\s+(\\d+(?:\\.\\d+)?)\\s+(.+)$");

    public List<PolicyChunk> chunk(PolicySource source) {
        Map<String, String> header = new LinkedHashMap<>();
        List<PolicyChunk> chunks = new ArrayList<>();
        String section = null;
        String title = null;
        StringBuilder body = new StringBuilder();
        for (String raw : source.content().split("\\R")) {
            String line = raw.stripTrailing();
            Matcher m = HEADING.matcher(line);
            if (m.matches()) {
                flush(source, header, section, title, body, chunks);
                section = m.group(1);
                title = m.group(2).trim();
                body = new StringBuilder();
            } else if (section == null) {
                int idx = line.indexOf(':');
                if (idx > 0 && !line.startsWith("#")) {
                    header.put(line.substring(0, idx).trim(), line.substring(idx + 1).trim());
                }
            } else {
                body.append(line).append('\n');
            }
        }
        flush(source, header, section, title, body, chunks);
        if (!header.containsKey("documentId") || !header.containsKey("version")) {
            throw new IllegalArgumentException("Policy document " + source.filename() + " requires documentId and version header fields");
        }
        return chunks.stream().map(c -> new PolicyChunk(c.chunkId(), header.get("documentId"), header.get("version"), c.source(), c.section(), c.title(), c.text(), header)).toList();
    }

    private void flush(PolicySource source, Map<String, String> header, String section, String title, StringBuilder body, List<PolicyChunk> out) {
        if (section == null || body.toString().isBlank()) {
            return;
        }
        String prefix = header.getOrDefault("chunkPrefix", initials(header.getOrDefault("documentId", source.filename())));
        out.add(new PolicyChunk(prefix + "-" + code(section), header.get("documentId"), header.get("version"), source.filename(), section, title,
                body.toString().strip(), header));
    }

    static String code(String section) {
        String[] parts = section.split("\\.");
        int major = Integer.parseInt(parts[0]);
        int minor = parts.length > 1 ? Integer.parseInt(parts[1]) : 0;
        return "%03d".formatted(minor < 10 ? major * 10 + minor : major * 100 + minor);
    }

    private static String initials(String id) {
        StringBuilder sb = new StringBuilder();
        for (String p : id.toLowerCase().split("[-_.\\s]+")) {
            if (!p.isEmpty() && !p.matches("\\d+") && !p.equals("bfs")) {
                sb.append(p.charAt(0));
            }
        }
        return sb.length() == 0 ? "doc" : sb.toString();
    }
}
