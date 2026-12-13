# Proposal

## Why

项目中字符串比较写法混乱：既有 `a.equals(b)`、`!a.equals(b)`，又有 `Enum.CONST.getCode().equals(...)`，一旦左侧为 `null` 就会抛 `NullPointerException`，且风格不统一。统一改用项目已有的 null 安全工具 `StringUtils.equals` / `StringUtils.notEquals`，可消除此类 NPE 并统一风格。

## What Changes

- 将所有**接收者为 String/CharSequence** 的 `a.equals(b)` 改为 `StringUtils.equals(a, b)`。
- 将所有对应的否定式 `!a.equals(b)` 改为 `StringUtils.notEquals(a, b)`。
- 覆盖形态：
  - getter 结果比较：`Enum.CONST.getCode()/getStatus()/getKey()/getValue()` 等。
  - 字符串字段比较：如 `Enum.CONST.status`。
  - 普通字符串变量、字符串常量（如 `SystemConstants.XXX`）、字符串字面量的比较。
- **明确不改**（非 CharSequence 或已安全）：
  - `Boolean.TRUE.equals(...)` / `Boolean.FALSE.equals(...)`（`Boolean` 不是 `CharSequence`）。
  - `Objects.equals(...)`（已 null 安全，且接受任意对象）。
  - `Class.equals(...)`、枚举 `.equals(...)`、`BigDecimal.equals(...)` 等非字符串对象比较。
  - `StringUtils` 内部使用的 `Strings.CS.equals` / `Strings.CI.equals`。
- 语义约束：`StringUtils.equals` 内部为 `Strings.CS.equals`，**大小写敏感语义不变**；仅新增 null 安全（receiver 为 null 时由抛 NPE 变为返回 false / notEquals 返回 true）。非 null 场景行为完全一致，因此不构成 **BREAKING**。

## Capabilities

### New Capabilities

无（纯重构，不引入新能力）。

### Modified Capabilities

无（行为契约未变化）。

> 本变更声明 `skip_specs: true`：它是行为不变的纯重构，按 OpenSpec 规范不产生 spec delta。

## Impact

- 代码：全仓 Java 中接收者为字符串的 `.equals(...)` 调用及对应 `!...equals(...)`。当前统计约 243 处 `.equals(`、59 处 `!...equals(`，需逐处判定类型后转换其中字符串部分。
- 模块：`folypay-common-*`、`folypay-modules-*`、`folypay-api-*`、`folypay-auth`、`folypay-example-*` 等所有含 Java 源码的模块。
- 依赖：仅复用 `org.dromara.common.core.utils.StringUtils`，无新增依赖。
- 风险：若误把非字符串 `.equals` 改掉，会因 `StringUtils.equals` 只接受 `CharSequence` 而**编译失败**，编译器可作为安全网；但反向（该改未改）不会报错，需要类型核对保证覆盖完整。
