# OWL/SHACL 建模,执行走 SQL

平台需要 W3C 本体栈,但账单查询是重聚合、重明细、带分表(ShardingSphere)的关系型查询;精度来自本体语义对 agent 的约束,不来自执行语言。因此本体用 OWL 表达、SHACL 在 CI 校验,数据查询由 agent 基于**口径**生成 SQL 执行;SPARQL 仅用于查询本体图本身(类、关系、指标的浏览与消歧)。

## Considered Options

- **OBDA(Ontop,SPARQL 执行)**:标准但对分表、窗口函数、复杂聚合的 SQL 翻译覆盖不足,放弃。
- **SWRL 规则推理**:"超期未付→逾期"这类派生判定放**口径**与 SQL 里,第一期不做推理,需要时再引入。
