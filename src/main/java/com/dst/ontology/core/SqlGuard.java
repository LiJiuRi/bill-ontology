package com.dst.ontology.core;

import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.expression.LongValue;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.schema.Table;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.select.Join;
import net.sf.jsqlparser.statement.select.Limit;
import net.sf.jsqlparser.statement.select.PlainSelect;
import net.sf.jsqlparser.statement.select.Select;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * run_sql 的护栏(共识 Q12):只读、表白名单、强制 LIMIT。
 * PII 脱敏不在这里做——在结果集上做(SqlTools.maskRows),能同时覆盖 SELECT *。
 * shortcut: 子查询/UNION/CTE 暂不支持(agent 改写成单层查询),需要时升级为完整 AST 遍历
 */
public class SqlGuard {

    public static class GuardException extends RuntimeException {
        public GuardException(String message) {
            super("SqlGuard: " + message);
        }
    }

    private final Set<String> allowedTables;
    private final int maxRows;

    public SqlGuard(Set<String> allowedTables, int maxRows) {
        this.allowedTables = normalized(allowedTables);
        this.maxRows = maxRows;
    }

    /** 校验并改写:非法抛 GuardException(消息直接反馈给 agent 自纠),合法返回注入 LIMIT 后的 SQL。 */
    public String prepare(String sql) {
        String s = sql == null ? "" : sql.strip();
        if (s.endsWith(";")) {
            s = s.substring(0, s.length() - 1);
        }
        Statement stmt;
        try {
            stmt = CCJSqlParserUtil.parse(s);
        } catch (JSQLParserException e) {
            throw new GuardException("SQL 解析失败,请检查语法(仅支持单条语句): " + e.getMessage());
        }
        if (!(stmt instanceof Select select)) {
            throw new GuardException("只允许 SELECT 查询");
        }
        if (!(select instanceof PlainSelect ps)) {
            throw new GuardException("暂不支持 UNION/子查询/CTE,请改写为单层简单 SELECT");
        }
        Set<String> tables = tablesOf(ps);
        if (tables.isEmpty()) {
            throw new GuardException("未能识别查询的表");
        }
        for (String t : tables) {
            if (!allowedTables.contains(t)) {
                throw new GuardException("表 " + t + " 不在白名单,可查表: " + String.join(", ", allowedTables));
            }
        }
        if (ps.getLimit() == null) {
            Limit limit = new Limit();
            limit.setRowCount(new LongValue(maxRows));
            ps.setLimit(limit);
        }
        return ps.toString();
    }

    private static Set<String> tablesOf(PlainSelect ps) {
        Set<String> tables = new HashSet<>();
        if (ps.getFromItem() instanceof Table t) {
            tables.add(t.getName().toLowerCase(Locale.ROOT));
        }
        if (ps.getJoins() != null) {
            for (Join j : ps.getJoins()) {
                if (j.getRightItem() instanceof Table t) {
                    tables.add(t.getName().toLowerCase(Locale.ROOT));
                }
            }
        }
        return tables;
    }

    private static Set<String> normalized(Set<String> in) {
        Set<String> out = new HashSet<>();
        for (String t : in) {
            out.add(t.toLowerCase(Locale.ROOT).strip());
        }
        return out;
    }
}
