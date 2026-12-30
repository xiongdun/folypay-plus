package com.folypay.mcpdb.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MCP 数据库查询服务配置
 *
 * @author xiongdun
 * @since 2026/12/29
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "folypay.mcp")
public class McpDbProperties {

    /**
     * MCP 端点鉴权 API Key
     */
    private String apiKey;

    /**
     * 查询限制配置
     */
    private Query query = new Query();

    /**
     * 脱敏配置
     */
    private Mask mask = new Mask();

    /**
     * 数据库连接配置
     */
    private Db db = new Db();

    /**
     * Nacos MCP 注册配置
     */
    private Nacos nacos = new Nacos();

    /**
     * 测试环境运维工具配置
     */
    private Ops ops = new Ops();

    /**
     * 查询限制配置
     *
     * @author xiongdun
     * @since 2026/12/29
     */
    @Getter
    @Setter
    public static class Query {

        /**
         * 单次查询最大返回行数（硬上限 200）
         */
        private int maxRows = 200;

        /**
         * 单次查询超时时间（秒，硬上限 10）
         */
        private int timeoutSeconds = 10;

        /**
         * 单个单元格最大字符长度
         */
        private int maxCellLength = 4096;
    }

    /**
     * 脱敏配置
     *
     * @author xiongdun
     * @since 2026/12/29
     */
    @Getter
    @Setter
    public static class Mask {

        /**
         * 额外脱敏规则：列名（忽略大小写和下划线）到 SensitiveStrategy 枚举名
         */
        private Map<String, String> extraRules = new LinkedHashMap<>();
    }

    /**
     * 数据库连接配置
     *
     * @author xiongdun
     * @since 2026/12/29
     */
    @Getter
    @Setter
    public static class Db {

        /**
         * 是否启用数据库连接
         */
        private boolean enabled = true;

        /**
         * MySQL 主机
         */
        private String host;

        /**
         * MySQL 端口
         */
        private int port = 3306;

        /**
         * 只读账号
         */
        private String username;

        /**
         * 只读账号密码
         */
        private String password;

        /**
         * 每个数据源连接池大小
         */
        private int poolSize = 3;

        /**
         * 数据源配置，key 为数据源名称
         */
        private Map<String, Datasource> datasources = new LinkedHashMap<>();
    }

    /**
     * 单个数据源配置
     *
     * @author xiongdun
     * @since 2026/12/29
     */
    @Getter
    @Setter
    public static class Datasource {

        /**
         * 数据库名
         */
        private String database;

        /**
         * 业务说明
         */
        private String description;
    }

    /**
     * Nacos MCP 注册配置
     *
     * @author xiongdun
     * @since 2026/12/29
     */
    @Getter
    @Setter
    public static class Nacos {

        /**
         * 是否启用 Nacos MCP 注册
         */
        private boolean enabled = true;

        /**
         * Nacos 服务地址
         */
        private String serverAddr;

        /**
         * Nacos 用户名
         */
        private String username;

        /**
         * Nacos 密码
         */
        private String password;

        /**
         * 命名空间
         */
        private String namespace = "public";

        /**
         * 注册的 MCP 服务名称
         */
        private String serverName = "folypay-mcp-db";

        /**
         * 注册的 MCP 服务版本
         */
        private String version = "1.0.0";

        /**
         * 对外暴露给客户端的地址
         */
        private String advertiseAddress = "127.0.0.1";

        /**
         * 对外暴露给客户端的端口
         */
        private int advertisePort = 9290;
    }

    /**
     * 测试环境运维工具配置
     *
     * @author xiongdun
     * @since 2026/12/29
     */
    @Getter
    @Setter
    public static class Ops {

        /**
         * 是否启用运维工具
         */
        private boolean enabled = false;

        /**
         * 容器内日志根目录（宿主机 /folypay 的只读挂载点）
         */
        private String logRoot = "/host/folypay";

        /**
         * 容器内测试机代码仓库目录
         */
        private String repoDir = "/workspace/folypay-plus";

        /**
         * 测试机部署分支
         */
        private String branch = "dev";

        /**
         * 允许操作的服务白名单，默认空表示全部拒绝
         */
        private List<String> services = new ArrayList<>();

        /**
         * Docker 状态类命令超时时间（秒）
         */
        private int commandTimeoutSeconds = 30;

        /**
         * 日志查询超时时间（秒）
         */
        private int logTimeoutSeconds = 10;

        /**
         * 日志单次最大返回行数
         */
        private int logMaxLines = 200;

        /**
         * 日志单次最大返回字符数
         */
        private int logMaxChars = 20000;

        /**
         * 发布命令超时时间（秒）
         */
        private int deployTimeoutSeconds = 1800;

        /**
         * 发布结果最大返回字符数
         */
        private int deployOutputMaxChars = 20000;
    }
}
