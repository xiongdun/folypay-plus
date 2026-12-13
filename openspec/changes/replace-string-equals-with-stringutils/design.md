# Design

## Context

见 `proposal.md - Why`。当前仓库约有 243 处 `.equals(`、59 处 `!...equals(`。`StringUtils.equals/notEquals` 位于 `org.dromara.common.core.utils.StringUtils`，签名 `equals(CharSequence, CharSequence)`，内部委托 `Strings.CS.equals`（**大小写敏感 + null 安全**）。因此只有当**接收者是 String/CharSequence** 时，改写才既语义等价又编译通过；接收者是 `Boolean`、`Class`、枚举、`BigDecimal`、任意 `Object` 时不能改写。

## Goals / Non-Goals

**Goals:**
- 把所有接收者为字符串的 `a.equals(b)` → `StringUtils.equals(a, b)`，`!a.equals(b)` → `StringUtils.notEquals(a, b)`。
- 每个被改文件都能解析出正确的 `StringUtils` 类型来源（项目工具类），保证编译通过、语义不变（大小写敏感）。
- 借助编译器作为"误改非字符串"的安全网。

**Non-Goals:**
- 不改 `Objects.equals(...)`、`Boolean.TRUE/FALSE.equals(...)`、`Class.equals(...)`、枚举/`BigDecimal` 等非字符串对象的 `.equals`。
- 不改 `equalsIgnoreCase`、`compareTo`、`contains` 等其他比较方式。
- 不调整业务逻辑或比较方向（保留原有 receiver/argument 位置）。
- 不做包名改名（属于另一个变更）。

## Decisions

### 1. 接收者类型判定：候选提取 + 类型核对 + 编译兜底
- 先正则提取全部 `.equals(` / `!...equals(` 调用点。
- 按接收者分类：
  - **跳过**：`Objects`、`Boolean.TRUE`/`Boolean.FALSE`、`StringUtils`/`Strings`、`.class` 结尾的 Class 对象、已知非字符串枚举/对象。
  - **转换**：接收者为字符串字面量（`"..."`）、已知返回 String 的 getter（`getCode/getStatus/getKey/getValue/getType/getNodeCode/...`）、项目字符串常量（如 `SystemConstants.*`）、声明为 `String` 的变量/字段。
  - **存疑**：回读该变量的声明/方法返回类型确认后再决定。
- 备选方案（未采用）：引入 JavaParser SymbolSolver 做全量类型解析。理由是投入产出比低——仓库已有清晰命名与有限形态，且**编译器本身能把"误改非 CharSequence"直接判为编译错误**，等价于一个免费的强校验；反向漏改则由逐点核对覆盖。

### 2. 改写形态：局部表达式替换
- `X.equals(Y)` → `StringUtils.equals(X, Y)`；`!X.equals(Y)` → `StringUtils.notEquals(X, Y)`。
- 用**括号配平**提取 `X`（从 `.equals` 向前回溯到表达式起点，处理方法链、cast、泛型）和 `Y`（`equals(` 后配平到 `)`）。
- 支持布尔表达式内嵌：`a.equals(b) && c.equals(d)`、`if (!a.equals(b))`、三元/return 场景逐一替换，不改变外层结构。
- 已存在的 `StringUtils.equals(...)` 跳过，避免二次包裹。

### 3. import 冲突处理
- 目标文件中若已 import `org.dromara.common.core.utils.StringUtils`（或位于同包 `org.dromara.common.core.utils`）→ 直接使用。
- 若该文件 import 了**同名但他源**的 `StringUtils`（如 `org.apache.commons.lang3.StringUtils`）或已用别名 → 追加显式 import 会冲突；此时改为使用全限定名 `org.dromara.common.core.utils.StringUtils.equals(...)`，或调整 import，保证解析到项目工具类。
- 若文件未 import，则新增 `import org.dromara.common.core.utils.StringUtils;`。

### 4. 语义与边界
- `StringUtils.equals` 为 CS（区分大小写），与原 `String.equals` 一致；仅 receiver 为 null 时由 NPE 变为 false。
- 保留原 receiver/argument 顺序，不做交换（避免改变潜在副作用求值顺序的可读性争议）。

## Risks / Trade-offs

- [误把非字符串 `.equals` 改掉] → 编译失败即暴露；按模块增量编译，逐个修正。
- [同名 StringUtils import 冲突] → 改写前扫描文件 import；冲突时用全限定名。
- [括号/表达式解析错误导致代码损坏] → 只对能完整配平提取的调用点改写；解析失败的留待人工处理并记录；每模块编译验证。
- [漏改（该改未改）] → 生成"候选清单 + 已改/跳过原因"记录，最后按清单复核覆盖。
- [null 语义变化] → 属于健壮性改进；不改变非 null 路径行为，无需业务回归。

## Migration Plan

1. 生成全仓候选清单，标注"转换/跳过/存疑"。
2. 按模块（common → api → modules → auth/example）分批改写，每批后 `mvn -o -q -DskipTests compile`。
3. 全量编译通过后，抽样 diff 复核；如异常，基于 git 单提交整体回滚。
