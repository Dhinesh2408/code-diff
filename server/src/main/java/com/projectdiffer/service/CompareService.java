package com.projectdiffer.service;

import com.projectdiffer.model.CompareResponse;
import com.projectdiffer.model.CompareResponse.FileDiff;
import com.projectdiffer.model.CompareResponse.ItemStatus;
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipFile;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class CompareService {

    public CompareResponse compare(MultipartFile leftZip, MultipartFile rightZip) throws Exception {
        Path work = Files.createTempDirectory("project-differ-");
        Path leftDir = work.resolve("left");
        Path rightDir = work.resolve("right");
        Files.createDirectories(leftDir);
        Files.createDirectories(rightDir);

        Path leftFile = work.resolve("left.zip");
        Path rightFile = work.resolve("right.zip");
        Files.copy(leftZip.getInputStream(), leftFile, StandardCopyOption.REPLACE_EXISTING);
        Files.copy(rightZip.getInputStream(), rightFile, StandardCopyOption.REPLACE_EXISTING);

        unzip(leftFile.toFile(), leftDir.toFile());
        unzip(rightFile.toFile(), rightDir.toFile());

        Map<String, FileInfo> leftMap = scan(leftDir);
        Map<String, FileInfo> rightMap = scan(rightDir);

        Set<String> allPaths = new TreeSet<>();
        allPaths.addAll(leftMap.keySet());
        allPaths.addAll(rightMap.keySet());

        List<ItemStatus> structure = new ArrayList<>();
        List<FileDiff> fileDiffs = new ArrayList<>();

        final long CONTENT_CAP_BYTES = 1024L * 1024L; // 1 MiB cap
        for (String path : allPaths) {
            FileInfo l = leftMap.get(path);
            FileInfo r = rightMap.get(path);
            if (l == null) {
                structure.add(new ItemStatus(path, "added", r.isDirectory ? "dir" : "file"));
                if (!r.isDirectory) fileDiffs.add(withOptionalContents(path, "added", null, null, r.path, CONTENT_CAP_BYTES));
            } else if (r == null) {
                structure.add(new ItemStatus(path, "removed", l.isDirectory ? "dir" : "file"));
                if (!l.isDirectory) fileDiffs.add(withOptionalContents(path, "removed", null, l.path, null, CONTENT_CAP_BYTES));
            } else {
                boolean sameType = l.isDirectory == r.isDirectory;
                if (!sameType) {
                    structure.add(new ItemStatus(path, "modified", r.isDirectory ? "dir" : "file"));
                    if (!r.isDirectory) fileDiffs.add(withOptionalContents(path, "modified", null, l.path, r.path, CONTENT_CAP_BYTES));
                } else if (l.isDirectory) {
                    structure.add(new ItemStatus(path, "unchanged", "dir"));
                } else {
                    if (Objects.equals(l.sha256, r.sha256)) {
                        structure.add(new ItemStatus(path, "unchanged", "file"));
                        fileDiffs.add(withOptionalContents(path, "unchanged", null, l.path, r.path, CONTENT_CAP_BYTES));
                    } else {
                        structure.add(new ItemStatus(path, "modified", "file"));
                        String leftStr = safeReadString(l.path, CONTENT_CAP_BYTES);
                        String rightStr = safeReadString(r.path, CONTENT_CAP_BYTES);
                        String diff = (leftStr != null && rightStr != null) ? unifiedDiff(leftStr, rightStr, path) : null;
                        boolean text = isTextFile(l.path) && isTextFile(r.path);
                        boolean truncated = isTruncated(l.path, CONTENT_CAP_BYTES) || isTruncated(r.path, CONTENT_CAP_BYTES);
                        fileDiffs.add(new FileDiff(path, "modified", diff, leftStr, rightStr, text, truncated));
                    }
                }
            }
        }

        return new CompareResponse(structure, fileDiffs);
    }

    private static class FileInfo {
        Path path;
        boolean isDirectory;
        String sha256;
    }

    private Map<String, FileInfo> scan(Path root) throws Exception {
        Map<String, FileInfo> map = new HashMap<>();
        Files.walk(root).forEach(p -> {
            if (p.equals(root)) return;
            String rel = root.relativize(p).toString().replace('\\', '/');
            if (isIgnored(rel)) return;
            FileInfo info = new FileInfo();
            info.path = p;
            info.isDirectory = Files.isDirectory(p);
            if (!info.isDirectory) {
                try {
                    info.sha256 = sha256(Files.readAllBytes(p));
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            }
            map.put(rel, info);
        });
        return map;
    }

    private boolean isIgnored(String rel) {
        String n = rel.endsWith("/") ? rel : rel + "/";
        return n.contains("/node_modules/") || n.startsWith("node_modules/")
                || n.contains("/.git/") || n.startsWith(".git/")
                || n.contains("/dist/") || n.startsWith("dist/")
                || n.contains("/build/") || n.startsWith("build/")
                || n.contains("/.next/") || n.startsWith(".next/")
                || n.contains("/out/") || n.startsWith("out/")
                || n.contains("/target/") || n.startsWith("target/")
                || n.contains("/vendor/") || n.startsWith("vendor/")
                || n.contains("/__pycache__/") || n.startsWith("__pycache__/")
                || n.contains("/.venv/") || n.startsWith(".venv/")
                || n.contains("/.idea/") || n.startsWith(".idea/")
                || n.contains("/.vscode/") || n.startsWith(".vscode/");
    }

    private String sha256(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(data);
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private String readString(Path p) throws IOException { return Files.readString(p); }

    private String safeReadString(Path p, long capBytes) {
        try {
            if (!isTextFile(p)) return null;
            long size = Files.size(p);
            if (size > capBytes) {
                byte[] bytes = Files.readAllBytes(p);
                String s = new String(bytes, 0, (int)Math.min(bytes.length, capBytes), StandardCharsets.UTF_8);
                return s;
            } else {
                return Files.readString(p);
            }
        } catch (Exception e) {
            return null;
        }
    }

    private boolean isTruncated(Path p, long capBytes) {
        try { return Files.size(p) > capBytes; } catch (Exception e) { return false; }
    }

    private boolean isTextFile(Path p) {
        try {
            String type = Files.probeContentType(p);
            if (type != null) {
                if (type.startsWith("text/")) return true;
                // treat json, xml, yaml etc as text
                if (type.contains("json") || type.contains("xml")) return true;
            }
            // Heuristic: check for NUL byte in first 8KB
            byte[] head = Files.readAllBytes(p);
            int len = Math.min(head.length, 8192);
            for (int i = 0; i < len; i++) {
                if (head[i] == 0) return false;
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private FileDiff withOptionalContents(String path, String status, String diff, Path left, Path right, long cap) {
        String leftStr = left != null ? safeReadString(left, cap) : null;
        String rightStr = right != null ? safeReadString(right, cap) : null;
        boolean text = (left != null && isTextFile(left)) || (right != null && isTextFile(right));
        boolean truncated = (left != null && isTruncated(left, cap)) || (right != null && isTruncated(right, cap));
        return new FileDiff(path, status, diff, leftStr, rightStr, text, truncated);
    }

    private void unzip(File zip, File destDir) throws IOException {
        try (ZipFile zf = new ZipFile(zip)) {
            Enumeration<ZipArchiveEntry> entries = zf.getEntries();
            while (entries.hasMoreElements()) {
                ZipArchiveEntry entry = entries.nextElement();
                File outFile = new File(destDir, entry.getName());
                if (entry.isDirectory()) {
                    outFile.mkdirs();
                } else {
                    outFile.getParentFile().mkdirs();
                    try (InputStream is = zf.getInputStream(entry); FileOutputStream fos = new FileOutputStream(outFile)) {
                        is.transferTo(fos);
                    }
                }
            }
        }
    }

    private String unifiedDiff(String left, String right, String path) {
        // Simple line-based diff (not optimized). For scalability, swap with JGit or diff-match-patch.
        List<String> a = Arrays.asList(left.split("\r?\n", -1));
        List<String> b = Arrays.asList(right.split("\r?\n", -1));
        StringBuilder sb = new StringBuilder();
        sb.append("--- a/").append(path).append("\n");
        sb.append("+++ b/").append(path).append("\n");
        int max = Math.max(a.size(), b.size());
        for (int i = 0; i < max; i++) {
            String lineA = i < a.size() ? a.get(i) : null;
            String lineB = i < b.size() ? b.get(i) : null;
            if (Objects.equals(lineA, lineB)) {
                if (lineA != null) sb.append(" ").append(lineA).append("\n");
            } else {
                if (lineA != null) sb.append("-").append(lineA).append("\n");
                if (lineB != null) sb.append("+").append(lineB).append("\n");
            }
        }
        return sb.toString();
    }
}


