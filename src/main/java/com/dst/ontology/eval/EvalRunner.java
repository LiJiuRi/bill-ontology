package com.dst.ontology.eval;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.agentscope.core.ReActAgent;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.UserMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 评测跑批:逐题问 agent,expected_value 为数值时自动判分(答案中任一数字与金标准等值即 PASS)。
 * 无金标准的题标记 MANUAL 留人工复核(ADR-0003 的执行器)。
 */
@Service
@ConditionalOnProperty(name = "ontology.agent.enabled", havingValue = "true")
public class EvalRunner {

    private static final Pattern NUMBER = Pattern.compile("\\d[\\d,]*(?:\\.\\d+)?");
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final ReActAgent agent;
    private final Path questionsFile;

    public EvalRunner(ReActAgent agent, @Value("${eval.path:eval}") String evalPath) {
        this.agent = agent;
        this.questionsFile = Path.of(evalPath, "questions.jsonl");
    }

    public List<Map<String, String>> loadQuestions() {
        try {
            List<Map<String, String>> items = new ArrayList<>();
            for (String line : Files.readAllLines(questionsFile)) {
                if (line.isBlank()) {
                    continue;
                }
                Map<?, ?> raw = MAPPER.readValue(line, Map.class);
                Map<String, String> m = new LinkedHashMap<>();
                raw.forEach((k, v) -> m.put(String.valueOf(k), v == null ? "" : String.valueOf(v)));
                items.add(m);
            }
            return items;
        } catch (IOException e) {
            throw new IllegalStateException("读取评测集失败: " + questionsFile, e);
        }
    }

    public Map<String, Object> run() {
        List<Map<String, String>> questions = loadQuestions();
        List<Map<String, Object>> results = new ArrayList<>();
        int pass = 0, fail = 0, manual = 0;
        for (Map<String, String> q : questions) {
            String id = q.getOrDefault("id", "?");
            String question = q.getOrDefault("question", "");
            String expected = q.getOrDefault("expected_value", "");
            long t0 = System.currentTimeMillis();
            String answer;
            try {
                Msg reply = agent.call(List.of(new UserMessage(question)), RuntimeContext.empty()).block();
                answer = reply == null ? "" : reply.getTextContent();
            } catch (Exception e) {
                answer = "执行异常: " + e.getMessage();
            }
            long ms = System.currentTimeMillis() - t0;
            String status = grade(answer, expected);
            switch (status) {
                case "PASS" -> pass++;
                case "FAIL" -> fail++;
                default -> manual++;
            }
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("id", id);
            r.put("question", question);
            r.put("status", status);
            r.put("expected", expected);
            r.put("ms", ms);
            r.put("answer", answer);
            results.add(r);
        }
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("total", results.size());
        report.put("pass", pass);
        report.put("fail", fail);
        report.put("manual", manual);
        report.put("results", results);
        return report;
    }

    /** 数值金标准:答案中任一数字(去千分位)与金标准 BigDecimal 等值即 PASS;无金标准 MANUAL。 */
    static String grade(String answer, String expected) {
        if (expected == null || expected.isBlank()) {
            return "MANUAL";
        }
        BigDecimal target;
        try {
            target = new BigDecimal(expected.replace(",", "").trim());
        } catch (NumberFormatException e) {
            return "MANUAL";
        }
        Matcher m = NUMBER.matcher(answer == null ? "" : answer);
        while (m.find()) {
            try {
                if (new BigDecimal(m.group().replace(",", "")).compareTo(target) == 0) {
                    return "PASS";
                }
            } catch (NumberFormatException ignored) {
                // 跳过畸形数字片段
            }
        }
        return "FAIL";
    }
}
