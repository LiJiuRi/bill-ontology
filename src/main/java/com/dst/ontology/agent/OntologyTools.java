package com.dst.ontology.agent;

import com.dst.ontology.core.OntologyService;
import io.agentscope.core.tool.Tool;
import io.agentscope.core.tool.ToolParam;

import java.util.List;
import java.util.Map;

/**
 * 暴露给 agent 的本体工具(只读)。run_sql(白名单+脱敏护栏)在 M1 下一步接入。
 */
public class OntologyTools {

    private final OntologyService ontology;

    public OntologyTools(OntologyService ontology) {
        this.ontology = ontology;
    }

    @Tool(name = "browse_ontology",
          description = "浏览账单本体的全部实体类:返回实体、中文名、说明和映射的数据库表",
          readOnly = true, concurrencySafe = true)
    public String browseOntology() {
        return render(ontology.listClasses());
    }

    @Tool(name = "resolve_term",
          description = "术语消歧:把业务术语(如 子账单/回款/核销/押金)解析为本体实体,返回定义与映射表。回答业务问题前必须先调用",
          readOnly = true, concurrencySafe = true)
    public String resolveTerm(
            @ToolParam(name = "term", description = "业务术语,支持中文名或别名") String term) {
        return render(ontology.resolveTerm(term));
    }

    @Tool(name = "get_metric",
          description = "查询指标口径(公式/粒度/来源表)。凡涉及金额汇总类问题,必须先调用本工具引用口径;formula 为 TODO 表示口径未定,不得当作准确答案",
          readOnly = true, concurrencySafe = true)
    public String getMetric(
            @ToolParam(name = "name", description = "指标名,如 实收金额;留空返回全部指标") String name) {
        return render(ontology.getMetrics(name));
    }

    private static String render(List<Map<String, String>> rows) {
        if (rows.isEmpty()) {
            return "本体中未匹配到任何实体";
        }
        StringBuilder sb = new StringBuilder();
        for (Map<String, String> r : rows) {
            sb.append("- ").append(r.getOrDefault("label", ""));
            if (!r.getOrDefault("table", "").isEmpty()) sb.append(" | 表: ").append(r.get("table"));
            if (!r.getOrDefault("formula", "").isEmpty()) sb.append(" | 口径: ").append(r.get("formula"));
            if (!r.getOrDefault("grain", "").isEmpty()) sb.append(" | 粒度: ").append(r.get("grain"));
            if (!r.getOrDefault("comment", "").isEmpty()) sb.append(" | 说明: ").append(r.get("comment"));
            sb.append("\n");
        }
        return sb.toString();
    }
}
