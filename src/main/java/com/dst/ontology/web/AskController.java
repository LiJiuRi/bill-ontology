package com.dst.ontology.web;

import io.agentscope.core.ReActAgent;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.UserMessage;
import io.agentscope.core.agent.RuntimeContext;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * M1 冒烟入口:POST /api/ask {"question": "..."}。M2 控制台上线后换 SSE。
 */
@RestController
@ConditionalOnProperty(name = "ontology.agent.enabled", havingValue = "true")
public class AskController {

    private final ReActAgent agent;

    public AskController(ReActAgent agent) {
        this.agent = agent;
    }

    @PostMapping("/api/ask")
    public Map<String, String> ask(@RequestBody Map<String, String> body) {
        Msg reply = agent
                .call(List.of(new UserMessage(body.get("question"))), RuntimeContext.empty())
                .block();
        return Map.of("answer", reply == null ? "" : reply.getTextContent());
    }
}
