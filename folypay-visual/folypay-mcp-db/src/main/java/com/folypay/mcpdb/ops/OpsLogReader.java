package com.folypay.mcpdb.ops;

import com.folypay.mcpdb.config.McpDbProperties;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 运维日志查询组件
 *
 * @author xiongdun
 * @since 2026/12/29
 */
public class OpsLogReader {

    /**
     * 支持读取的日志文件名
     */
    public static final List<String> ALLOWED_FILES = List.of("console.log", "error.log", "info.log");

    /**
     * 日志行数硬上限
     */
    public static final int HARD_MAX_LINES = 500;

    /**
     * 日志字符数硬上限
     */
    public static final int HARD_MAX_CHARS = 50_000;

    /**
     * 单次最大匹配数硬上限
     */
    public static final int HARD_MAX_MATCHES = 200;

    private static final long MAX_TAIL_READ_BYTES = 2L * 1024 * 1024;

    private static final Pattern TIMESTAMP_PATTERN = Pattern.compile("^(\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2})");

    private static final DateTimeFormatter TIMESTAMP_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final McpDbProperties properties;
    private final OpsServiceWhitelist whitelist;

    /**
     * 构造日志查询组件
     *
     * @param properties 配置
     * @param whitelist  服务白名单
     * @author xiongdun
     * @since 2026/12/29
     */
    public OpsLogReader(McpDbProperties properties, OpsServiceWhitelist whitelist) {
        this.properties = properties;
        this.whitelist = whitelist;
    }

    /**
     * 读取最近日志
     *
     * @param service 服务名
     * @param file    日志文件名，默认 console.log
     * @param lines   返回行数
     * @return 日志查询结果
     * @author xiongdun
     * @since 2026/12/29
     */
    public LogQueryResult tailLogs(String service, String file, Integer lines) {
        long deadline = deadlineNanos();
        String svc = whitelist.requireAllowed(service);
        McpDbProperties.Ops ops = properties.getOps();
        Path root = requireLogRoot(ops);
        String fileName = resolveFileName(file);
        int limit = resolveLineLimit(ops, lines);
        int maxChars = resolveMaxChars(ops);
        Path path = resolveLogFile(root, svc, fileName);
        if (!Files.isRegularFile(path)) {
            throw new OpsExecutionException("日志文件不存在: " + fileName + " (service=" + svc + ")");
        }
        checkDeadline(deadline);

        List<String> tail = readTail(path, limit, deadline);
        boolean lineTruncated = tail.size() > limit;
        if (lineTruncated) {
            tail = tail.subList(tail.size() - limit, tail.size());
        }
        List<String> masked = tail.stream().map(OpsLogMasker::mask).toList();
        CharBoundedLines bounded = boundFromEnd(masked, maxChars, deadline);
        return new LogQueryResult(svc, fileName, bounded.lines(), lineTruncated || bounded.truncated());
    }

    /**
     * 按关键字与时间范围检索日志
     *
     * @param service    服务名
     * @param keyword    关键字
     * @param minutes    最近分钟数
     * @param maxMatches 最大匹配数
     * @param file       日志文件名，为空时检索所有存在的日志文件
     * @return 日志查询结果
     * @author xiongdun
     * @since 2026/12/29
     */
    public LogQueryResult searchLogs(String service, String keyword, Integer minutes, Integer maxMatches, String file) {
        long deadline = deadlineNanos();
        String svc = whitelist.requireAllowed(service);
        if (keyword == null || keyword.isBlank()) {
            throw new OpsRejectedException("日志关键字不能为空");
        }
        String trimmedKeyword = keyword.trim();
        int rangeMinutes = Math.max(1, Math.min(minutes == null ? 30 : minutes, 1440));
        int limit = Math.max(1, Math.min(maxMatches == null ? 50 : maxMatches, HARD_MAX_MATCHES));
        McpDbProperties.Ops ops = properties.getOps();
        Path root = requireLogRoot(ops);
        int maxChars = resolveMaxChars(ops);
        List<String> files = resolveSearchFiles(root, svc, file);
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(rangeMinutes);
        String lowerKeyword = trimmedKeyword.toLowerCase(Locale.ROOT);

        List<String> matches = new ArrayList<>();
        int totalChars = 0;
        boolean truncated = false;
        int countFiles = files.size();
        for (String fileName : files) {
            Path path = resolveLogFile(root, svc, fileName);
            if (!Files.isRegularFile(path)) {
                continue;
            }
            try (BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                String line;
                int lineNo = 0;
                while ((line = reader.readLine()) != null) {
                    lineNo++;
                    if ((lineNo & 1023) == 0) {
                        checkDeadline(deadline);
                    }
                    if (!line.toLowerCase(Locale.ROOT).contains(lowerKeyword)) {
                        continue;
                    }
                    if (isBeforeCutoff(line, cutoff)) {
                        continue;
                    }
                    String masked = (countFiles > 1 ? "[" + fileName + "] " : "") + OpsLogMasker.mask(line);
                    if (matches.size() >= limit || totalChars + masked.length() + 1 > maxChars) {
                        truncated = true;
                        break;
                    }
                    matches.add(masked);
                    totalChars += masked.length() + 1;
                }
            } catch (IOException e) {
                throw new OpsExecutionException("读取日志文件失败: " + fileName + ": " + e.getMessage(), e);
            }
            if (truncated) {
                break;
            }
        }
        if (matches.isEmpty() && files.isEmpty()) {
            throw new OpsExecutionException("日志文件不存在: service=" + svc);
        }
        return new LogQueryResult(svc, file == null || file.isBlank() ? String.join(",", files) : files.get(0),
            matches, truncated);
    }

    /**
     * 解析日志根目录
     *
     * @param ops 运维配置
     * @return 日志根目录
     * @author xiongdun
     * @since 2026/12/29
     */
    private Path requireLogRoot(McpDbProperties.Ops ops) {
        if (ops.getLogRoot() == null || ops.getLogRoot().isBlank()) {
            throw new OpsRejectedException("运维日志根目录未配置（MCP_OPS_LOG_ROOT）");
        }
        Path root = Paths.get(ops.getLogRoot()).toAbsolutePath().normalize();
        if (!Files.isDirectory(root)) {
            throw new OpsRejectedException("运维日志根目录不存在: " + root);
        }
        return root;
    }

    /**
     * 解析日志文件名
     *
     * @param file 日志文件名
     * @return 规范化日志文件名
     * @author xiongdun
     * @since 2026/12/29
     */
    private String resolveFileName(String file) {
        if (file == null || file.isBlank()) {
            return ALLOWED_FILES.get(0);
        }
        String trimmed = file.trim();
        if (!ALLOWED_FILES.contains(trimmed)) {
            throw new OpsRejectedException("不支持的日志文件: " + trimmed + "，允许: " + String.join("、", ALLOWED_FILES));
        }
        return trimmed;
    }

    /**
     * 解析行数限制
     *
     * @param ops   运维配置
     * @param lines 请求行数
     * @return 有效行数
     * @author xiongdun
     * @since 2026/12/29
     */
    private int resolveLineLimit(McpDbProperties.Ops ops, Integer lines) {
        int configured = Math.max(1, Math.min(ops.getLogMaxLines(), HARD_MAX_LINES));
        if (lines == null) {
            return configured;
        }
        if (lines <= 0) {
            throw new OpsRejectedException("日志行数必须大于 0");
        }
        return Math.min(lines, configured);
    }

    /**
     * 解析字符数限制
     *
     * @param ops 运维配置
     * @return 有效字符数
     * @author xiongdun
     * @since 2026/12/29
     */
    private int resolveMaxChars(McpDbProperties.Ops ops) {
        return Math.max(1, Math.min(ops.getLogMaxChars(), HARD_MAX_CHARS));
    }

    /**
     * 解析服务日志文件路径并校验边界
     *
     * @param root     日志根目录
     * @param service  服务名
     * @param fileName 日志文件名
     * @return 日志文件路径
     * @author xiongdun
     * @since 2026/12/29
     */
    private Path resolveLogFile(Path root, String service, String fileName) {
        String shortName = whitelist.logDirName(service);
        Path baseDir = root.resolve(shortName).normalize();
        Path logsDir = baseDir.resolve("logs").normalize();
        Path appDir = logsDir.resolve(service).normalize();
        Path serviceLogDir = Files.isDirectory(appDir) ? appDir : logsDir;
        Path file = serviceLogDir.resolve(fileName).normalize();
        if (!file.startsWith(serviceLogDir) || !file.startsWith(logsDir) || !file.startsWith(root)) {
            throw new OpsRejectedException("日志路径越界: " + fileName);
        }
        try {
            if (Files.exists(file)) {
                Path realRoot = root.toRealPath();
                Path realFile = file.toRealPath();
                if (!realFile.startsWith(realRoot)) {
                    throw new OpsRejectedException("日志路径越界: " + fileName);
                }
                return realFile;
            }
        } catch (IOException e) {
            throw new OpsExecutionException("校验日志路径失败: " + e.getMessage(), e);
        }
        return file;
    }

    /**
     * 解析需要检索的日志文件
     *
     * @param root    日志根目录
     * @param service 服务名
     * @param file    日志文件名
     * @return 日志文件名列表
     * @author xiongdun
     * @since 2026/12/29
     */
    private List<String> resolveSearchFiles(Path root, String service, String file) {
        if (file != null && !file.isBlank()) {
            String fileName = resolveFileName(file);
            Path path = resolveLogFile(root, service, fileName);
            if (!Files.isRegularFile(path)) {
                throw new OpsExecutionException("日志文件不存在: " + fileName + " (service=" + service + ")");
            }
            return List.of(fileName);
        }
        List<String> existing = new ArrayList<>();
        for (String candidate : ALLOWED_FILES) {
            Path path = resolveLogFile(root, service, candidate);
            if (Files.isRegularFile(path)) {
                existing.add(candidate);
            }
        }
        if (existing.isEmpty()) {
            throw new OpsExecutionException("日志文件不存在: service=" + service);
        }
        return existing;
    }

    /**
     * 读取日志尾部指定行数
     *
     * @param path     日志文件
     * @param limit    行数
     * @param deadline 截止时间纳秒
     * @return 日志行
     * @author xiongdun
     * @since 2026/12/29
     */
    private List<String> readTail(Path path, int limit, long deadline) {
        try {
            long length = Files.size(path);
            long position = Math.max(0, length - MAX_TAIL_READ_BYTES);
            checkDeadline(deadline);
            byte[] bytes = new byte[(int) (length - position)];
            try (RandomAccessFile raf = new RandomAccessFile(path.toFile(), "r")) {
                raf.seek(position);
                raf.readFully(bytes);
            }
            String content = new String(bytes, StandardCharsets.UTF_8);
            if (position > 0) {
                int firstNewline = content.indexOf('\n');
                content = firstNewline >= 0 ? content.substring(firstNewline + 1) : "";
            }
            List<String> allLines = content.lines().toList();
            if (allLines.size() <= limit) {
                return allLines;
            }
            return new ArrayList<>(allLines.subList(allLines.size() - limit - 1, allLines.size()));
        } catch (IOException e) {
            throw new OpsExecutionException("读取日志文件失败: " + e.getMessage(), e);
        }
    }

    /**
     * 从尾部按字符数限制日志行
     *
     * @param lines    日志行
     * @param maxChars 最大字符数
     * @param deadline 截止时间纳秒
     * @return 限制后的日志行
     * @author xiongdun
     * @since 2026/12/29
     */
    private CharBoundedLines boundFromEnd(List<String> lines, int maxChars, long deadline) {
        List<String> bounded = new ArrayList<>();
        int chars = 0;
        boolean truncated = false;
        for (int i = lines.size() - 1; i >= 0; i--) {
            checkDeadline(deadline);
            String line = lines.get(i);
            if (chars + line.length() + 1 > maxChars) {
                if (bounded.isEmpty()) {
                    bounded.add(line.length() > maxChars ? line.substring(line.length() - maxChars) : line);
                }
                truncated = true;
                break;
            }
            bounded.add(0, line);
            chars += line.length() + 1;
        }
        return new CharBoundedLines(bounded, truncated);
    }

    /**
     * 判断日志时间是否早于截止时间
     *
     * @param line   日志行
     * @param cutoff 截止时间
     * @return 是否早于截止时间
     * @author xiongdun
     * @since 2026/12/29
     */
    private boolean isBeforeCutoff(String line, LocalDateTime cutoff) {
        Matcher matcher = TIMESTAMP_PATTERN.matcher(line);
        if (!matcher.find()) {
            return false;
        }
        try {
            return LocalDateTime.parse(matcher.group(1), TIMESTAMP_FORMATTER).isBefore(cutoff);
        } catch (DateTimeParseException e) {
            return false;
        }
    }

    /**
     * 计算日志查询截止时间
     *
     * @return 截止时间纳秒
     * @author xiongdun
     * @since 2026/12/29
     */
    private long deadlineNanos() {
        int timeoutSeconds = Math.max(1, properties.getOps().getLogTimeoutSeconds());
        return System.nanoTime() + timeoutSeconds * 1_000_000_000L;
    }

    /**
     * 检查日志查询是否超时
     *
     * @param deadline 截止时间纳秒
     * @author xiongdun
     * @since 2026/12/29
     */
    private void checkDeadline(long deadline) {
        if (System.nanoTime() > deadline) {
            throw new OpsExecutionException("日志查询超时");
        }
    }

    /**
     * 字符数限制后的日志结果
     *
     * @param lines     日志行
     * @param truncated 是否截断
     * @author xiongdun
     * @since 2026/12/29
     */
    private record CharBoundedLines(List<String> lines, boolean truncated) {
    }
}
