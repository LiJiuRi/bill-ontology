package com.dst.ontology.core;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 护栏自检:不依赖真实数据库。 */
class SqlGuardTest {

    private final SqlGuard guard = new SqlGuard(
            Set.of("bill_base_info_0", "bill_pay_info", "bill_returned_bank_info"), 200);

    @Test
    void allowsSimpleSelectAndInjectsLimit() {
        String out = guard.prepare("SELECT id, amount FROM bill_pay_info WHERE status = 2");
        assertTrue(out.toLowerCase().contains("limit"), "应注入 LIMIT: " + out);
    }

    @Test
    void keepsExplicitLimit() {
        String out = guard.prepare("SELECT id FROM bill_pay_info LIMIT 5");
        assertTrue(out.toLowerCase().contains("5"));
    }

    @Test
    void allowsJoinOnWhitelistedTables() {
        String out = guard.prepare(
                "SELECT a.id FROM bill_pay_info a JOIN bill_returned_bank_info b ON a.bank_id = b.id");
        assertTrue(out.toLowerCase().contains("join"));
    }

    @Test
    void rejectsNonSelect() {
        assertThrows(SqlGuard.GuardException.class,
                () -> guard.prepare("UPDATE bill_pay_info SET status = 1"));
        assertThrows(SqlGuard.GuardException.class,
                () -> guard.prepare("DELETE FROM bill_pay_info"));
    }

    @Test
    void rejectsTableNotInWhitelist() {
        assertThrows(SqlGuard.GuardException.class,
                () -> guard.prepare("SELECT * FROM nc_receivable_master"));
    }

    @Test
    void rejectsMultiStatement() {
        assertThrows(SqlGuard.GuardException.class,
                () -> guard.prepare("SELECT 1; DROP TABLE bill_pay_info"));
    }

    @Test
    void messageIsModelActionable() {
        SqlGuard.GuardException e = assertThrows(SqlGuard.GuardException.class,
                () -> guard.prepare("SELECT * FROM unknown_table"));
        assertTrue(e.getMessage().contains("SqlGuard:"), "拒绝消息应带前缀供 agent 自纠");
        assertEquals(200, guard.prepare("SELECT 1 FROM bill_pay_info").toLowerCase()
                .contains("limit 200") ? 200 : 0);
    }
}
