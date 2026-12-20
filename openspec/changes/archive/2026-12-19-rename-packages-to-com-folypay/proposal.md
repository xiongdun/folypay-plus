# Proposal

## Why

当前项目沿用上游 RuoYi-Vue-Plus 的 `org.dromara` 命名空间，与自有品牌 `folypay` 不一致。统一将**仓库自有源码**的 Java 包名、Maven 坐标与相关配置改为 `com.folypay`，使代码、构建、RPC 契约与代码生成模板使用同一命名空间。

## What Changes

- Java 源码：所有**自有**包 `org.dromara.<root>` → `com.folypay.<root>`（17 个根：`ai,auth,common,credit,demo,gateway,gen,job,mall,modules,resource,risk,snailai,snailjob,stream,system,workflow`），同时迁移目录 `src/*/java/org/dromara/...` → `src/*/java/com/folypay/...`，并同步 `package`/`import`。
- Maven：根与各模块 `<groupId>org.dromara</groupId>` → `<groupId>com.folypay</groupId>`，模块间依赖坐标同步。
- 配置/资源：Nacos `mapperPackage`/`typeAliasesPackage`/`base-packages`、`@EsMapperScan` 扫描包、MyBatis mapper XML `namespace`、`META-INF/spring/*.imports`（30 个）等。
- 代码生成器：`folypay-gen` 的 7 个 `.ftl` 模板改为生成 `com.folypay` 包。
- 文档：`.codex/skills/.../backend.md` 等引用同步。
- **BREAKING**：
  - Maven 坐标 `org.dromara:*` → `com.folypay:*`，外部消费者/CI 需同步。
  - Dubbo 接口全限定名变化，RPC 契约随之变化。
  - 部署环境 Nacos 配置、已有 mapper XML 命名空间需同步更新。

## 关键边界：只改自有包，不改第三方

`org.dromara.*` 中以下为**第三方库**（来自 jar），**绝不能**改名：
- Java 包：`org.dromara.easyes`、`org.dromara.mica`、`org.dromara.sms4j`、`org.dromara.warm`（warm-flow）。
- Maven groupId：`org.dromara.sms4j`、`org.dromara.mica-mqtt`、`org.dromara.easy-es`。

## Capabilities

### New Capabilities

无（纯结构重构，不改变业务行为）。

### Modified Capabilities

无（需求不变）。

> 本变更声明 `skip_specs: true`：包/坐标改名属结构重构，行为契约不变，不产生 spec delta。

## Impact

- Java：约 1378 个自有源码文件（分布在 52 个 `src/main/java` 与 31 个 `src/test/java` 的 `org/dromara` 根），含 `package`、`import`、全限定名引用。
- Maven：329 处 `<groupId>org.dromara</groupId>` 及模块间依赖坐标；`.flattened-pom.xml` 由构建插件重新生成，不手工改。
- 资源：34 个 mapper XML 命名空间、30 个 `AutoConfiguration.imports`、3 处 Nacos yml、1 处 `@EsMapperScan`、7 个 gen 模板、3 个 json。
- 文档：`.codex/skills/.../backend.md` 等。
- 工具链：需全量 `mvn` 重新编译；IDEA 索引需重建；测试代码一并迁移。
