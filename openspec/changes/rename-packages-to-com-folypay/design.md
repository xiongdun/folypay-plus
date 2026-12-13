# Design

## Context

见 `proposal.md`。仓库有 17 个自有包根（`org.dromara.{ai,auth,common,credit,demo,gateway,gen,job,mall,modules,resource,risk,snailai,snailjob,stream,system,workflow}`），约 1378 个 Java 文件；同时依赖 4 个第三方 `org.dromara.*` Java 包（`easyes/mica/sms4j/warm`）与 3 个第三方 Maven groupId（`org.dromara.sms4j/mica-mqtt/easy-es`）。构建为 Maven 多模块，Spring Boot 组件扫描依赖包路径，MyBatis 通过 `mapperPackage`/`typeAliasesPackage` 与 XML `namespace` 定位，代码生成器依赖 `.ftl` 模板。

## Goals / Non-Goals

**Goals:**
- 将自有包、目录、Maven 坐标、扫描配置、mapper XML、自动装配声明、代码生成模板统一为 `com.folypay`。
- 保证全量编译通过，并尽可能保证运行时（组件扫描、Mapper 扫描、Dubbo 引用）正常。
- 目录迁移保留 git 历史。

**Non-Goals:**
- 不改第三方 `org.dromara.{easyes,mica,sms4j,warm}` 的 import 与 `org.dromara.{sms4j,mica-mqtt,easy-es}` 的 groupId。
- 不改 `com.aizuda.*`、`com.baomidou.*` 等其他命名空间（含 vendored 代码）。
- 不改 `openspec/changes/archive/` 下的历史规划文档。
- 不做行为/逻辑变更。

## Decisions

### 1. 精确替换集合，拒绝全局盲替换
- 只替换 `org.dromara.<17 个自有根>` → `com.folypay.<同根>`。
- 实现对 Java/配置/资源文本：按"`org.dromara.` 后紧跟自有根"匹配替换；`easyes/mica/sms4j/warm` 白名单排除。
- 备选（未采用）：`sed 's/org.dromara/com.folypay/g'` 全局替换——会破坏第三方 import，不可用。

### 2. 目录用 `git mv`，与 package 行同批原子改
- `src/main/java`、`src/test/java` 下 `org/dromara/<root>` → `com/folypay/<root>`，用 `git mv` 保留 rename 历史。
- 同一批次更新所有 `package`/`import`/FQCN，避免中间态导致 IDE 大量报错。
- 每模块迁移后立即编译，尽早暴露漏改。

### 3. Maven 坐标
- 精确替换 `<groupId>org.dromara</groupId>` → `<groupId>com.folypay</groupId>`（项目 groupId 与模块间依赖坐标均为此精确 tag）。
- 不动 `org.dromara.sms4j/mica-mqtt/easy-es`。
- `.flattened-pom.xml` 不手改：删除后由 `flatten-maven-plugin` 重新生成。

### 4. 配置与资源（易漏点）
- `script/config/nacos/*.yml`：`mapperPackage`、`typeAliasesPackage`、`base-packages` 改 `com.folypay`。
- `@EsMapperScan("org.dromara.**.esmapper")` 等硬编码扫描包改 `com.folypay`。
- MyBatis mapper XML：`<mapper namespace="org.dromara...">` 改前缀。
- `META-INF/spring/*.AutoConfiguration.imports`（30 个）内部类名改前缀。
- `folypay-gen` 的 7 个 `.ftl` 模板改为生成 `com.folypay`。
- `spel-extension.json`、demo json 等文本引用改前缀。
- `.codex/skills/.../backend.md` 同步。

### 5. 验证层次
- 编译：全量 `mvn -o -q -DskipTests compile`。
- 启动冒烟：至少启动 `folypay-system`/`folypay-auth` 各一个，确认 Spring 组件扫描与 MyBatis Mapper 扫描正常（`@MapperScan` 依赖配置）。
- 静态核对：`grep` 自建包无残留、第三方包未被误改。

## Risks / Trade-offs

- [第三方 `org.dromara` 被误改] → 白名单排除 + 改后 `grep` 复核 easyes/mica/sms4j/warm 数量不变。
- [目录与 package 不一致导致编译/扫描异常] → `git mv` 与 package 行同批提交，按模块编译。
- [Nacos 部署配置未同步] → 代码内改 `script/config/nacos`，并在交付说明中标注运行环境需同步。
- [`.flattened-pom.xml` 陈旧] → 删除重建。
- [Dubbo 契约变化影响外部调用方] → 已列为 BREAKING，需发布说明。
- [IDEA/本地缓存] → 迁移后提示 reimport/清缓存。

## Migration Plan

1. 固化替换规则与白名单，生成受影响文件清单。
2. 按模块（common → api → modules → auth/gateway/visual/example）执行 `git mv` + 包名替换，每模块编译。
3. 改 pom 坐标 → 改配置/资源/模板/文档。
4. 删除 `.flattened-pom.xml`，全量 `mvn -o -q -DskipTests compile`。
5. 启动冒烟 + `grep` 复核；异常则整体 `git revert`。
