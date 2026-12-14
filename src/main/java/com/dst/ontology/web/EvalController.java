package com.dst.ontology.web;

import com.dst.ontology.eval.EvalRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** 控制台-评测看板页:评测集列表与一键跑批。 */
@RestController
@RequestMapping("/api/eval")
@ConditionalOnProperty(name = "ontology.agent.enabled", havingValue = "true")
public class EvalController {

    private final EvalRunner evalRunner;

    public EvalController(EvalRunner evalRunner) {
        this.evalRunner = evalRunner;
    }

    @GetMapping("/questions")
    public List<Map<String, String>> questions() {
        return evalRunner.loadQuestions();
    }

    @PostMapping("/run")
    public Map<String, Object> run() {
        return evalRunner.run();
    }
}
