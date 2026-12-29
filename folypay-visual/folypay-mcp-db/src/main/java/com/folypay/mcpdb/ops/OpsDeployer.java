package com.folypay.mcpdb.ops;

import com.folypay.mcpdb.config.McpDbProperties;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 测试环境自动发布组件
 *
 * @author xiongdun
 * @since 2026/12/29
 */
public class OpsDeployer {

    private static final int MAX_GIT_OUTPUT_CHARS = 20_000;

    private static final int HARD_MAX_DEPLOY_OUTPUT_CHARS = 50_000;

    private static final Pattern COMMIT_PATTERN = Pattern.compile("^[0-9a-fA-F]{4,40}$");

    private final McpDbProperties properties;
    private final OpsServiceWhitelist whitelist;
    private final OpsCommandRunner commandRunner;

    /**
     * 构造发布组件
     *
     * @param properties    配置
     * @param whitelist     服务白名单
     * @param commandRunner 命令执行器
     * @author xiongdun
     * @since 2026/12/29
     */
    public OpsDeployer(McpDbProperties properties, OpsServiceWhitelist whitelist, OpsCommandRunner commandRunner) {
        this.properties = properties;
        this.whitelist = whitelist;
        this.commandRunner = commandRunner;
    }

    /**
     * 执行测试环境服务发布
     *
     * @param service        服务名
     * @param expectedCommit 预期提交，可为空
     * @return 发布结果
     * @author xiongdun
     * @since 2026/12/29
     */
    public DeployResult deploy(String service, String expectedCommit) {
        long start = System.nanoTime();
        whitelist.requireConfigured();
        String svc = whitelist.requireDeployAllowed(service);
        McpDbProperties.Ops ops = properties.getOps();
        Path repoDir = requireRepoDir(ops);
        String branch = requireBranch(ops);
        String expected = expectedCommit == null ? "" : expectedCommit.trim();
        if (!expected.isEmpty() && !COMMIT_PATTERN.matcher(expected).matches()) {
            throw new OpsRejectedException("预期提交格式不正确，应为 4-40 位十六进制提交号");
        }

        validateWorktree(repoDir, branch);
        CommandResult pull = runGit(repoDir, List.of("pull", "--ff-only"));
        if (!pull.success()) {
            return failure(svc, pull, pull.timedOut() ? "git pull 超时" : "git pull 失败", start);
        }
        if (!expected.isEmpty()) {
            CommandResult head = runGit(repoDir, List.of("rev-parse", "HEAD"));
            if (!head.success()) {
                return failure(svc, head, "获取当前提交失败", start);
            }
            String actual = head.output().trim();
            if (!actual.toLowerCase().startsWith(expected.toLowerCase())) {
                throw new OpsRejectedException("预期提交不一致: expected=" + expected + ", actual=" + actual);
            }
        }

        Path script = repoDir.resolve("script/docker/release.sh").normalize();
        if (!script.startsWith(repoDir) || !Files.isRegularFile(script)) {
            throw new OpsRejectedException("找不到发布脚本: script/docker/release.sh");
        }
        int timeoutSeconds = Math.max(1, ops.getDeployTimeoutSeconds());
        int maxOutputChars = Math.max(1, Math.min(ops.getDeployOutputMaxChars(), HARD_MAX_DEPLOY_OUTPUT_CHARS));
        CommandResult release;
        try {
            release = commandRunner.run(List.of("bash", script.toString(), "--services", svc, "--up"),
                timeoutSeconds, maxOutputChars);
        } catch (OpsExecutionException e) {
            throw new OpsExecutionException("发布脚本启动失败: " + e.getMessage(), e);
        }
        boolean success = release.success();
        String summary;
        if (success) {
            summary = "发布成功";
        } else if (release.timedOut()) {
            summary = "发布超时（超过 " + timeoutSeconds + " 秒）";
        } else {
            summary = "发布失败（退出码 " + release.exitCode() + "）";
        }
        return new DeployResult(svc, success, release.exitCode(), release.timedOut(), summary,
            release.output(), release.outputTruncated(), elapsedMillis(start));
    }

    /**
     * 校验工作区干净且分支匹配
     *
     * @param repoDir 代码目录
     * @param branch  部署分支
     * @author xiongdun
     * @since 2026/12/29
     */
    private void validateWorktree(Path repoDir, String branch) {
        CommandResult status = runGit(repoDir, List.of("status", "--porcelain"));
        if (!status.success()) {
            throw new OpsExecutionException("git 工作区状态检查失败: " + status.output().trim());
        }
        if (!status.output().isBlank()) {
            throw new OpsRejectedException("测试机代码目录存在未提交修改，拒绝发布");
        }
        CommandResult currentBranch = runGit(repoDir, List.of("rev-parse", "--abbrev-ref", "HEAD"));
        if (!currentBranch.success()) {
            throw new OpsExecutionException("git 分支检查失败: " + currentBranch.output().trim());
        }
        String actualBranch = currentBranch.output().trim();
        if (!branch.equals(actualBranch)) {
            throw new OpsRejectedException("当前分支 " + actualBranch + " 与配置部署分支 " + branch + " 不一致");
        }
    }

    /**
     * 执行 git 命令
     *
     * @param repoDir 代码目录
     * @param args    git 参数
     * @return 执行结果
     * @author xiongdun
     * @since 2026/12/29
     */
    private CommandResult runGit(Path repoDir, List<String> args) {
        List<String> command = new ArrayList<>();
        command.add("git");
        command.add("-C");
        command.add(repoDir.toString());
        command.addAll(args);
        int timeoutSeconds = Math.max(60, Math.min(properties.getOps().getCommandTimeoutSeconds(), 300));
        try {
            return commandRunner.run(command, timeoutSeconds, MAX_GIT_OUTPUT_CHARS);
        } catch (OpsExecutionException e) {
            throw new OpsExecutionException("git 命令执行失败: " + e.getMessage(), e);
        }
    }

    /**
     * 解析代码仓库目录
     *
     * @param ops 运维配置
     * @return 仓库目录
     * @author xiongdun
     * @since 2026/12/29
     */
    private Path requireRepoDir(McpDbProperties.Ops ops) {
        if (ops.getRepoDir() == null || ops.getRepoDir().isBlank()) {
            throw new OpsRejectedException("运维代码目录未配置（MCP_OPS_REPO_DIR）");
        }
        Path repoDir = Paths.get(ops.getRepoDir()).toAbsolutePath().normalize();
        if (!Files.isDirectory(repoDir)) {
            throw new OpsRejectedException("运维代码目录不存在: " + repoDir);
        }
        return repoDir;
    }

    /**
     * 解析部署分支
     *
     * @param ops 运维配置
     * @return 部署分支
     * @author xiongdun
     * @since 2026/12/29
     */
    private String requireBranch(McpDbProperties.Ops ops) {
        if (ops.getBranch() == null || ops.getBranch().isBlank()) {
            throw new OpsRejectedException("运维部署分支未配置（MCP_OPS_BRANCH）");
        }
        return ops.getBranch().trim();
    }

    /**
     * 构造失败发布结果
     *
     * @param service 服务名
     * @param result  命令结果
     * @param summary 失败摘要
     * @param start   开始时间纳秒
     * @return 发布结果
     * @author xiongdun
     * @since 2026/12/29
     */
    private DeployResult failure(String service, CommandResult result, String summary, long start) {
        return new DeployResult(service, false, result.exitCode(), result.timedOut(), summary,
            result.output(), result.outputTruncated(), elapsedMillis(start));
    }

    /**
     * 计算耗时毫秒
     *
     * @param start 开始时间纳秒
     * @return 耗时毫秒
     * @author xiongdun
     * @since 2026/12/29
     */
    private long elapsedMillis(long start) {
        return (System.nanoTime() - start) / 1_000_000L;
    }
}
