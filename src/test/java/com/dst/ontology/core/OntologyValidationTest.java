package com.dst.ontology.core;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * SHACL 门禁 + 本体最小健全性。mvn verify 必须全绿才允许合并(ADR-0003 第一道闸)。
 */
class OntologyValidationTest {

    private final OntologyService svc = new OntologyService(Path.of("ontology"));

    @Test
    void shaclConforms() {
        List<String> violations = svc.validate();
        assertEquals(List.of(), violations, () -> "SHACL 校验未通过:\n" + String.join("\n", violations));
    }

    @Test
    void mainChainClassesPresent() {
        List<Map<String, String>> classes = svc.listClasses();
        assertTrue(classes.size() >= 6, "主链路 6 个实体类必须存在,实际: " + classes.size());
    }

    @Test
    void termResolutionWorks() {
        List<Map<String, String>> hits = svc.resolveTerm("回款");
        assertTrue(hits.stream().anyMatch(r -> r.get("label").contains("回款")),
                "术语'回款'应能消歧到 BankReturned: " + hits);
    }

    @Test
    void metricsCarryCaliber() {
        List<Map<String, String>> metrics = svc.getMetrics("");
        assertTrue(metrics.size() >= 3, "至少 3 个主链路指标");
        for (Map<String, String> m : metrics) {
            assertTrue(!m.getOrDefault("formula", "").isEmpty(), m.get("label") + " 缺口径公式");
            assertTrue(!m.getOrDefault("grain", "").isEmpty(), m.get("label") + " 缺粒度");
            assertTrue(!m.getOrDefault("table", "").isEmpty(), m.get("label") + " 缺来源表");
        }
    }
}
