# Tasks

## 1. 盘点与分类

- [x] 1.1 全仓提取所有 `.equals(` 与 `!...equals(` 调用点，产出候选清单（文件:行 + 接收者表达式 + 实参表达式），并统计总数（当前基线约 243 / 59）；用清单行数与 grep 计数一致来验证。
- [x] 1.2 对每个候选点判定接收者类型，标记为「转换 / 跳过 / 存疑」并写明依据（如 `Boolean.TRUE`、`Objects`、`.class`、已知 String getter/常量、String 变量）；验收：清单无「存疑」项，或存疑项均已回读声明后确定。

## 2. 按模块改写

- [x] 2.1 改写 `folypay-common-*` 中的字符串 `.equals`/`!...equals`，验证方式：`mvn -o -q -pl <该模块> -am -DskipTests compile` 通过。
- [x] 2.2 改写 `folypay-api-*` 中的字符串比较，验证方式：对应模块编译通过。
- [x] 2.3 改写 `folypay-modules-*`（system/credit/workflow/resource/gen/job 等）中的字符串比较，验证方式：对应模块编译通过。
- [x] 2.4 改写 `folypay-auth`、`folypay-example-*` 及其余模块中的字符串比较，验证方式：对应模块编译通过。

## 3. import 与排除项处理

- [x] 3.1 为被改文件补齐 `org.dromara.common.core.utils.StringUtils` import；若存在同名 `StringUtils`（如 commons-lang3）冲突，改用全限定名或调整 import；验证方式：编译通过且 `grep` 确认无重复/冲突 import。
- [x] 3.2 复核 `Objects.equals`、`Boolean.TRUE/FALSE.equals`、`.class` 的 `Class.equals`、枚举/`BigDecimal` 的 `.equals` 均未被改写；验证方式：这些调用点 grep 数量与改造前一致。

## 4. 验证与交付

- [x] 4.1 执行全量 `mvn -o -q -DskipTests compile` 通过。
- [x] 4.2 抽样检查改动 diff，确认 `X.equals(Y)` 均正确改为 `StringUtils.equals(X, Y)`、否定式为 `StringUtils.notEquals(X, Y)`，且未改变参数顺序/外层逻辑。
- [x] 4.3 用清单覆盖率复核：所有「转换」项已改、所有「跳过」项保持原样；输出一份简短的改动/跳过清单供评审。

## Workflow follow-up

- 评审通过后归档该变更，并确认归档结果。
