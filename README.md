# dst-bill-ontology

DST 账单域本体平台:本体建模 → data-agent 高精确度自然语言查询 → 统一控制台。

## 架构(四层,全 Java)

```
控制台(Vue3 + Element Plus + Cytoscape,M2)── 三页:本体图谱(只读)/ 对话查询 / 评测看板
Spring Boot 服务
 ├─ AgentScope Java 2.0.5(ReActAgent)← 智谱 GLM(OpenAI 兼容端点,环境变量 GLM_API_KEY)
 │    tools: browse_ontology / resolve_term / get_metric(run_sql 待接入,见下)
 └─ OntologyService:Jena 装载 + SPARQL 查本体图 + TopBraid SHACL 校验
本体仓:ontology/*.ttl(git 唯一事实源,ADR-0002)
 └─ 指标口径层:metrics.ttl,指标是一等公民
评测与演化:eval/questions.jsonl + mvn verify(SHACL 门禁)→ 评测门禁(ADR-0003)
```

## 快速开始

需要 JDK 17(本机 Zulu 17)。

```bash
export JAVA_HOME=~/Library/Java/JavaVirtualMachines/zulu-17.jdk/Contents/Home
mvn verify                     # SHACL 门禁 + 单测,PR 合并前必须全绿
```

启用 data-agent(冒烟):

```bash
export GLM_API_KEY=你的智谱key
# application.yml: ontology.agent.enabled=true
mvn spring-boot:run
curl -X POST localhost:8090/api/ask -H 'Content-Type: application/json' \
     -d '{"question": "核销金额的口径是什么?"}'
```

注意:本机默认 `java` 是 JDK 8,直接 `java -jar` 会报 class file version 61.0 错误;跑 jar 必须用 `$JAVA_HOME/bin/java`(`mvn` 认 JAVA_HOME,不受影响)。2026-12-13 已实测:GLM 经智谱 Anthropic 端点冒烟通过。

## 控制台(M2)

启用 agent + db 后浏览器开 `http://localhost:8090`,三页:

- **本体图谱**:实体/关系力导图(Cytoscape),点节点看详情与列注解;下方指标口径表
- **对话查询**:聊天式自然语言问答(答案含口径引用)
- **评测看板**:一键跑批 `eval/questions.jsonl`,数值金标准自动判分,出正确率汇总

接口:`GET /api/ontology/graph|metrics`、`POST /api/ask`、`GET /api/eval/questions`、`POST /api/eval/run`。

## 里程碑

- **M1 ✅** 骨架+SHACL 门禁+SQL 护栏+本体(19 实体/6 指标全口径)+评测 4/4 金标准验证
- **M2 ✅** 三页控制台(vendored 前端,无 node 工具链)+评测跑批 REST 化
- **M2.1** SSE 流式对话、账号角色、内网部署
- **M3** 勾兑族/逾期族扩域;参考 auto-ontology 连接器/PII 检测;评测集 50 题

## 目录

| 路径 | 用途 |
|---|---|
| `ontology/*.ttl` | 本体 + 指标口径(git 唯一事实源) |
| `ontology/shacl/` | SHACL 约束(CI 门禁) |
| `ontology/EXCLUDED.md` | 垃圾表排除清单 |
| `eval/` | 评测集与门禁规则 |
| `docs/adr/` | 架构决策记录 |
| `GLOSSARY.md` | 平台术语表(业务术语见 dst-bill-meta-repo/CONTEXT.md) |

## 参考

- EvoOntology(门控演化方法论):/Users/lixu/IdeaProjects/EvoOntology
- NVIDIA auto-ontology(控制台/连接器/PII 参考):/Users/lixu/IdeaProjects/auto-ontology
- AgentScope Java 文档:https://java.agentscope.io/v2.0.5/en/docs
