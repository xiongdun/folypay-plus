package com.folypay.mcpdb.ops;

import com.folypay.mcpdb.config.McpDbProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * OpsDeployer 单元测试
 *
 * @author xiongdun
 * @since 2026/12/29
 */
@DisplayName("测试环境自动发布")
class OpsDeployerTest {

    @TempDir
    Path tempDir;

    private McpDbProperties properties;
    private Path repoDir;
    private Path marker;

    @BeforeEach
    void setUp() throws Exception {
        properties = new McpDbProperties();
        properties.getOps().setEnabled(true);
        properties.getOps().setBranch("dev");
        properties.getOps().setDeployTimeoutSeconds(30);
        repoDir = tempDir.resolve("repo");
        marker = tempDir.resolve("release-args.txt");
        createGitRepository(repoDir, marker);
        properties.getOps().setRepoDir(repoDir.toString());
    }

    @Test
    @DisplayName("干净仓库且预期提交一致时执行拉取和固定发布脚本")
    void shouldDeployCleanRepository() throws Exception {
        String head = gitOutput(repoDir, "rev-parse", "HEAD").trim();
        OpsDeployer deployer = deployer(new OpsCommandRunner(), List.of("folypay-mall"));

        DeployResult result = deployer.deploy("folypay-mall", head);

        assertTrue(result.success());
        assertEquals("folypay-mall", result.service());
        assertEquals(0, result.exitCode());
        assertFalse(result.timedOut());
        assertEquals("发布成功", result.summary());
        assertTrue(result.output().contains("release ok"));
        assertEquals("--services folypay-mall --up", Files.readString(marker).trim());
    }

    @Test
    @DisplayName("工作区存在未提交修改时拒绝发布")
    void shouldRejectDirtyWorktree() throws IOException {
        Files.writeString(repoDir.resolve("dirty.txt"), "dirty");
        OpsDeployer deployer = deployer(new OpsCommandRunner(), List.of("folypay-mall"));

        OpsRejectedException ex = assertThrows(OpsRejectedException.class,
            () -> deployer.deploy("folypay-mall", null));

        assertTrue(ex.getMessage().contains("未提交修改"));
        assertFalse(Files.exists(marker));
    }

    @Test
    @DisplayName("当前分支与配置部署分支不一致时拒绝发布")
    void shouldRejectBranchMismatch() throws Exception {
        git(repoDir, "checkout", "-b", "feature");
        OpsDeployer deployer = deployer(new OpsCommandRunner(), List.of("folypay-mall"));

        OpsRejectedException ex = assertThrows(OpsRejectedException.class,
            () -> deployer.deploy("folypay-mall", null));

        assertTrue(ex.getMessage().contains("不一致"));
        assertFalse(Files.exists(marker));
    }

    @Test
    @DisplayName("预期提交与拉取后的 HEAD 不一致时拒绝发布")
    void shouldRejectExpectedCommitMismatch() {
        OpsDeployer deployer = deployer(new OpsCommandRunner(), List.of("folypay-mall"));

        OpsRejectedException ex = assertThrows(OpsRejectedException.class,
            () -> deployer.deploy("folypay-mall", "deadbeef"));

        assertTrue(ex.getMessage().contains("预期提交不一致"));
        assertFalse(Files.exists(marker));
    }

    @Test
    @DisplayName("白名单为空、自身发布和配置缺失均被拒绝")
    void shouldRejectInvalidDeployConfiguration() {
        OpsDeployer emptyWhitelist = deployer(new OpsCommandRunner(), List.of());
        OpsRejectedException noWhitelist = assertThrows(OpsRejectedException.class,
            () -> emptyWhitelist.deploy("folypay-mall", null));
        assertTrue(noWhitelist.getMessage().contains("MCP_OPS_SERVICES"));

        OpsDeployer selfDeploy = deployer(new OpsCommandRunner(), List.of("folypay-mcp-db"));
        OpsRejectedException self = assertThrows(OpsRejectedException.class,
            () -> selfDeploy.deploy("folypay-mcp-db", null));
        assertTrue(self.getMessage().contains("不允许通过 folypay-mcp-db 发布自身服务"));

        properties.getOps().setRepoDir("");
        OpsRejectedException missingRepo = assertThrows(OpsRejectedException.class,
            () -> deployer(new OpsCommandRunner(), List.of("folypay-mall")).deploy("folypay-mall", null));
        assertTrue(missingRepo.getMessage().contains("MCP_OPS_REPO_DIR"));

        properties.getOps().setRepoDir(tempDir.toString());
        properties.getOps().setBranch("");
        OpsRejectedException missingBranch = assertThrows(OpsRejectedException.class,
            () -> deployer(new OpsCommandRunner(), List.of("folypay-mall")).deploy("folypay-mall", null));
        assertTrue(missingBranch.getMessage().contains("MCP_OPS_BRANCH"));
    }

    @Test
    @DisplayName("发布脚本非零退出返回失败摘要且不自动重试")
    void shouldReturnFailureWhenReleaseScriptFails() throws IOException {
        StubCommandRunner runner = new StubCommandRunner();
        runner.handler = command -> {
            if (command.contains("status")) {
                return ok("");
            }
            if (command.contains("--abbrev-ref")) {
                return ok("dev\n");
            }
            if (command.contains("pull")) {
                return ok("Already up to date\n");
            }
            return new CommandResult(7, false, "build failed\nERROR detail", false, 120L);
        };
        ensureReleaseScript();

        DeployResult result = deployer(runner, List.of("folypay-mall")).deploy("folypay-mall", null);

        assertFalse(result.success());
        assertEquals(7, result.exitCode());
        assertFalse(result.timedOut());
        assertTrue(result.summary().contains("退出码 7"));
        assertTrue(result.output().contains("build failed"));
        long releaseInvocations = runner.commands.stream()
            .filter(command -> command.stream().anyMatch(arg -> arg.endsWith("release.sh")))
            .count();
        assertEquals(1, releaseInvocations);
    }

    @Test
    @DisplayName("发布脚本超时返回超时标记和部分输出")
    void shouldReturnTimeoutWhenReleaseScriptTimesOut() throws IOException {
        StubCommandRunner runner = new StubCommandRunner();
        runner.handler = command -> {
            if (command.contains("status")) {
                return ok("");
            }
            if (command.contains("--abbrev-ref")) {
                return ok("dev\n");
            }
            if (command.contains("pull")) {
                return ok("");
            }
            return new CommandResult(-1, true, "partial output", false, 30_000L);
        };
        ensureReleaseScript();

        DeployResult result = deployer(runner, List.of("folypay-mall")).deploy("folypay-mall", null);

        assertFalse(result.success());
        assertTrue(result.timedOut());
        assertEquals(-1, result.exitCode());
        assertTrue(result.summary().contains("超时"));
        assertTrue(result.output().contains("partial output"));
    }

    @Test
    @DisplayName("git pull 失败时返回失败结果")
    void shouldReturnFailureWhenGitPullFails() throws IOException {
        StubCommandRunner runner = new StubCommandRunner();
        runner.handler = command -> {
            if (command.contains("status")) {
                return ok("");
            }
            if (command.contains("--abbrev-ref")) {
                return ok("dev\n");
            }
            return new CommandResult(1, false, "fatal: not possible to fast-forward", false, 50L);
        };
        ensureReleaseScript();

        DeployResult result = deployer(runner, List.of("folypay-mall")).deploy("folypay-mall", null);

        assertFalse(result.success());
        assertEquals(1, result.exitCode());
        assertTrue(result.summary().contains("git pull 失败"));
        assertTrue(result.output().contains("fast-forward"));
    }

    private OpsDeployer deployer(OpsCommandRunner runner, List<String> services) {
        return new OpsDeployer(properties, new OpsServiceWhitelist(services), runner);
    }

    private void ensureReleaseScript() throws IOException {
        Path script = repoDir.resolve("script/docker/release.sh");
        Files.createDirectories(script.getParent());
        Files.writeString(script, "#!/usr/bin/env bash\necho release ok\n");
    }

    private void createGitRepository(Path repo, Path markerFile) throws Exception {
        Files.createDirectories(repo);
        git(repo, "init");
        git(repo, "config", "user.email", "test@example.com");
        git(repo, "config", "user.name", "Test");
        git(repo, "checkout", "-b", "dev");
        Path script = repo.resolve("script/docker/release.sh");
        Files.createDirectories(script.getParent());
        Files.writeString(script, "#!/usr/bin/env bash\necho \"$@\" > '" + markerFile + "'\necho release ok\n");
        git(repo, "add", ".");
        git(repo, "commit", "-m", "init");
        Path remote = tempDir.resolve("remote.git");
        Files.createDirectories(remote);
        git(remote, "init", "--bare");
        git(remote, "symbolic-ref", "HEAD", "refs/heads/dev");
        git(repo, "remote", "add", "origin", remote.toString());
        git(repo, "push", "-u", "origin", "dev");
    }

    private void git(Path dir, String... args) throws Exception {
        Process process = process(dir, args);
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int exitCode = process.waitFor();
        if (exitCode != 0) {
            throw new IllegalStateException("git failed: " + String.join(" ", args) + "\n" + output);
        }
    }

    private String gitOutput(Path dir, String... args) throws Exception {
        Process process = process(dir, args);
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int exitCode = process.waitFor();
        if (exitCode != 0) {
            throw new IllegalStateException("git failed: " + String.join(" ", args) + "\n" + output);
        }
        return output;
    }

    private Process process(Path dir, String... args) throws IOException {
        List<String> command = new ArrayList<>();
        command.add("git");
        command.add("-C");
        command.add(dir.toString());
        command.addAll(List.of(args));
        return new ProcessBuilder(command).redirectErrorStream(true).start();
    }

    private CommandResult ok(String output) {
        return new CommandResult(0, false, output, false, 2L);
    }

    private static final class StubCommandRunner extends OpsCommandRunner {

        private final List<List<String>> commands = new ArrayList<>();
        private Function<List<String>, CommandResult> handler;

        @Override
        public CommandResult run(List<String> command, int timeoutSeconds, int maxOutputChars) {
            commands.add(List.copyOf(command));
            return handler.apply(command);
        }
    }
}
