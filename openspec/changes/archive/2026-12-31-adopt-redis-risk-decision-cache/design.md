# Design

## Context

`RiskStrategyVersionServiceImpl.compiledCache` 和 `DecisionVariablePreparer.parsedVariableCache` 当前是本机 `ConcurrentHashMap`。项目已有 `RedisUtils`、`RedissonClient` 和风险外部缓存实践，可直接复用连接与序列化基础，但决策制品需要版本化、低延迟和一致性语义。

## Goals / Non-Goals

**Goals:**

- 多实例共享冻结编译结果，重启后无需重新访问数据库构建。
- 发布状态变化可快速传播，在线门禁绝不因缓存放行。
- Redis故障时可降级且可观测。

**Non-Goals:**

- 不缓存客户变量值、决策结论、审批结果或幂等状态。
- 不用 Redis 替代权威数据库、发布审批或审计证据。
- 不在本变更引入新 Redis 集群或替换序列化基础设施。

## Decisions

### Redis为共享L2，本机为短期L1

Redis保存可序列化的规范化策略定义、已解析变量计划 DTO和模型制品；实例命中 Redis 后仅在本地构建一次 `CompiledStrategy`/AST并放入有界 L1。L1键带共享代际，收到失效或TTL到期即丢弃。这样跨实例共享预热结果，同时保留热请求本地对象复用。

### 冻结内容与在线资格分离

策略内容、变量定义和模型制品按版本与哈希缓存，内容不可变。当前冠军、ACTIVE发布、灰度桶、暂停/回滚和模型在线资格继续由实时权威目录决定，可增加带代际的短TTL路由缓存，但任何状态写操作必须推进代际。

### 键与值格式

统一前缀 `risk:decision:v1`，例如：

```text
risk:decision:v1:strategy:{versionId}:{artifactHash}
risk:decision:v1:variable-plan:{setId}:{version}:{artifactHash}
risk:decision:v1:model:{modelVersionId}:{artifactHash}
risk:decision:v1:epoch:{scene}
risk:decision:v1:warm:{instanceId}
```

值包含 schemaVersion、kind、业务版本、hash、generatedAt、payload。反序列化先校验 schema与hash再转换；未知 schema拒绝使用。

### 代际失效与事件

状态写路径在数据库事务成功后推进 Redis epoch，并发布失效事件；其他实例收到后清空受影响L1。事件可复用现有 Outbox/Redis Stream 可靠投递，关键路由仍在每次请求校验权威 epoch/状态，避免消息丢失导致错误放量。

### 原子回源和预热

未命中使用 Redisson 短租约锁或 Redis SETNX single-flight，仅一个实例查库构建并写回；等待者有界等待后回源或降级。启动时读取 ACTIVE发布/启用模型版本预热共享键；每个实例加载并校验本机L1后报告 ready。

### 降级策略

配置 `risk.decision-cache.redis.read-timeout/max-stale/fallback-enabled`。Redis异常记录计数并尝试受控本机L1；若L1无法证明最新代际或模型资格则查询权威数据库，仍失败时按决策等待/技术失败处理，绝不缓存通过结论。

## Risks / Trade-offs

- [Redis增加一次网络访问] → 热请求命中本机L1；L1未命中才访问Redis，Redis共享减少数据库和编译成本。
- [失效事件丢失或延迟] → 冻结内容按hash可安全复用，在线资格以权威代际/状态为准；事件只用于加速L1清理。
- [缓存序列化版本升级] → schemaVersion与key前缀v1；发布升级时并行新旧缓存或直接失效旧前缀。
- [Redis故障] → 有界超时、DB回退、就绪探针和告警；不把Redis变成不可替代的决策唯一来源。

## Migration Plan

保留数据库和现有本机缓存为回退；配置开关先启用双读校验，随后切成Redis L2+L1，最后启用预热就绪门禁。回滚可切回本地/数据库路径，不迁移业务数据。

## Open Questions

- 具体Redis DB、TTL与单键大小上限采用现网Nacos配置，实施前读取运行配置确认，不改变业务契约。
