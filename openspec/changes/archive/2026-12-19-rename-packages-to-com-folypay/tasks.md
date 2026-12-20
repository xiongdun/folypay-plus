# Tasks

## 1. 基线与替换规则

- [x] 1.1 生成受影响文件清单：17 个自有包根下的 Java、pom、mapper XML、`*.imports`、yml、`.ftl`、json、md；验证清单覆盖 `grep -rl "org.dromara"` 的仓库自有部分（排除第三方 easyes/mica/sms4j/warm 与 archive 文档）。
- [x] 1.2 固化替换规则与白名单（仅 `org.dromara.<17 根>` → `com.folypay.<17 根>`；排除 `org.dromara.{easyes,mica,sms4j,warm}` 与 `<groupId>org.dromara.{sms4j,mica-mqtt,easy-es}</groupId>`）；验证：对样例文件试跑，第三方引用保持不变。

## 2. Java 包与目录迁移（按模块分批）

- [x] 2.1 `folypay-common-*` 的 `src/main/java`、`src/test/java` 下 `org/dromara/<root>` 执行 `git mv` 到 `com/folypay/<root>`，并改 `package`/`import`；验证：`mvn -o -q -pl folypay-common/... -am -DskipTests compile` 通过，且 `find` 无残留 `org/dromara` 目录。
- [x] 2.2 `folypay-api-*` 同步迁移并改包名；验证：对应模块编译通过。
- [x] 2.3 `folypay-modules-*`（system/credit/workflow/resource/gen/job）同步迁移并改包名；验证：对应模块编译通过。
- [x] 2.4 `folypay-auth`、`folypay-gateway`、`folypay-visual/*`、`folypay-example/*` 同步迁移并改包名；验证：对应模块编译通过，且 `grep -rn "^package org\.dromara" --include=*.java` 为 0。

## 3. Maven 坐标

- [x] 3.1 将所有 pom 中精确 `<groupId>org.dromara</groupId>` 改为 `<groupId>com.folypay</groupId>`（含根 pom 与模块间依赖坐标）；验证：`grep -rc "<groupId>org.dromara</groupId>"` 全仓为 0，其余 `org.dromara.sms4j/mica-mqtt/easy-es` 保持原样。
- [x] 3.2 删除陈旧 `.flattened-pom.xml` 并触发重新生成；验证：`mvn -o -q -DskipTests compile` 后重新出现且 groupId 为 `com.folypay`。

## 4. 配置、资源与模板

- [x] 4.1 更新 `script/config/nacos/*.yml` 的 `mapperPackage`/`typeAliasesPackage`/`base-packages` 为 `com.folypay`；验证：grep 无 `org.dromara`（第三方 `com.aizuda` 除外）。
- [x] 4.2 更新硬编码扫描注解（如 `@EsMapperScan("org.dromara.**.esmapper")`）与 34 个 mapper XML 的 `namespace`；验证：`grep -rn "namespace=\"org\.dromara"` 为 0。
- [x] 4.3 更新 30 个 `META-INF/spring/*.AutoConfiguration.imports` 内的类名；验证：全仓 `.imports` 无 `org.dromara` 自有类残留。
- [x] 4.4 更新 `folypay-gen` 的 7 个 `.ftl` 模板、`spel-extension.json` 与 demo json；验证：grep 模板/资源无 `org.dromara` 自有引用。

## 5. 文档

- [x] 5.1 更新 `.codex/skills/folypay-plus-ai-coding/references/backend.md` 等文档中的包引用；验证：grep 文档无过时 `org.dromara` 自有引用（archive 历史文档除外）。

## 6. 验证与交付

- [x] 6.1 全量 `mvn -o -q -DskipTests compile` 通过。
- [x] 6.2 启动冒烟：启动 `folypay-system` 或 `folypay-auth` 一个实例，确认组件扫描与 MyBatis Mapper 扫描正常（无 `NoSuchBean`/`Invalid bound statement`）；验证：启动日志无相关异常。
- [x] 6.3 复核第三方未误改：`org.dromara.{easyes,mica,sms4j,warm}` import 数与 `org.dromara.{sms4j,mica-mqtt,easy-es}` groupId 数与改造前一致。
- [x] 6.4 输出迁移报告：改动文件数、残留 `org.dromara` 统计（仅剩第三方/archive）、需在部署环境同步的 Nacos 配置项。

## Workflow follow-up

- 评审与运行环境配置同步后归档该变更，并确认归档结果。
