package com.dst.ontology.agent;

import com.dst.ontology.core.SqlGuard;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.agentscope.core.tool.Tool;
import io.agentscope.core.tool.ToolParam;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * run_sql:只读查 dst_db_bill。护栏=SqlGuard(白名单+强制 LIMIT)+ 超时 + 结果级 PII 脱敏(共识 Q12)。
 */
public class SqlTools {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final DataSource dataSource;
    private final SqlGuard guard;
    private final Set<String> piiColumns;
    private final int timeoutSeconds;

    public SqlTools(DataSource dataSource, SqlGuard guard, Set<String> piiColumns, int timeoutSeconds) {
        this.dataSource = dataSource;
        this.guard = guard;
        this.piiColumns = Set.copyOf(piiColumns);
        this.timeoutSeconds = timeoutSeconds;
    }

    @Tool(name = "run_sql",
          description = "在账单库(dst_db_bill)只读执行 SELECT:仅白名单表、自动加 LIMIT、结果自动脱敏。查询前必须已用 resolve_term 消歧实体;涉及金额汇总必须引用 get_metric 的口径",
          readOnly = true, concurrencySafe = true)
    public String runSql(
            @ToolParam(name = "sql", description = "单层简单 SELECT,不允许子查询/UNION;表须在白名单内") String sql) {
        String prepared = guard.prepare(sql);
        JdbcTemplate jt = new JdbcTemplate(dataSource);
        jt.setQueryTimeout(timeoutSeconds);
        jt.setMaxRows(1000);
        List<Map<String, Object>> rows = jt.queryForList(prepared);
        rows.forEach(this::maskRow);
        try {
            return MAPPER.writeValueAsString(rows);
        } catch (Exception e) {
            return String.valueOf(rows);
        }
    }

    /** 结果级脱敏:覆盖 SELECT * 的场景,显式点名的 PII 列同样被脱敏。 */
    private void maskRow(Map<String, Object> row) {
        for (String key : row.keySet()) {
            String col = key.toLowerCase(Locale.ROOT);
            if (piiColumns.stream().anyMatch(col::contains)) {
                Object v = row.get(key);
                row.replace(key, v == null ? null : mask(String.valueOf(v)));
            }
        }
    }

    private static String mask(String v) {
        if (v.length() <= 4) {
            return "****";
        }
        return v.substring(0, 3) + "****" + v.substring(v.length() - 2);
    }
}
