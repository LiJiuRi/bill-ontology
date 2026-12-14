package com.dst.ontology.agent;

import com.dst.ontology.core.OntologyService;
import com.dst.ontology.core.SqlGuard;
import io.agentscope.core.ReActAgent;
import io.agentscope.core.tool.Toolkit;
import io.agentscope.extensions.model.anthropic.AnthropicChatModel;
import io.agentscope.extensions.model.anthropic.formatter.AnthropicChatFormatter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;
import java.util.List;
import java.util.Set;

/**
 * GLM(智谱)经 Anthropic 协议端点(open.bigmodel.cn/api/anthropic)接入 AgentScope Java 2.0.5。
 * 默认关闭(ontology.agent.enabled=false),无 GLM_API_KEY 也能启动、能跑 CI。
 */
@Configuration
@ConditionalOnProperty(name = "ontology.agent.enabled", havingValue = "true")
public class AgentConfig {

    @Bean
    public AnthropicChatModel glmModel(
            @Value("${ontology.glm.base-url:https://open.bigmodel.cn/api/anthropic}") String baseUrl,
            @Value("${ontology.glm.model:glm-4.6}") String modelName) {
        String apiKey = System.getenv("GLM_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("未设置 GLM_API_KEY 环境变量");
        }
        return AnthropicChatModel.builder()
                .apiKey(apiKey)
                .baseUrl(baseUrl)
                .modelName(modelName)
                .stream(true)
                .formatter(new AnthropicChatFormatter())
                .build();
    }

    @Bean
    public ReActAgent billAgent(OntologyService ontologyService, AnthropicChatModel model,
                                ObjectProvider<DataSource> dataSource,
                                ObjectProvider<SqlGuard> sqlGuard,
                                @Value("${ontology.db.pii-columns:}") List<String> piiColumns,
                                @Value("${ontology.db.timeout-seconds:30}") int timeoutSeconds) {
        Toolkit toolkit = new Toolkit();
        toolkit.registerTool(new OntologyTools(ontologyService));
        DataSource ds = dataSource.getIfAvailable();
        SqlGuard guard = sqlGuard.getIfAvailable();
        if (ds != null && guard != null) {
            toolkit.registerTool(new SqlTools(ds, guard, Set.copyOf(piiColumns), timeoutSeconds));
        }

        String sysPrompt = String.join("\n",
                "你是 DST 账单中心的 data-agent,帮助财务/运营同事用自然语言查账单数据。",
                "规则:",
                "1. 回答任何业务问题前,必须先用 resolve_term 消歧涉及的实体;",
                "2. 涉及金额汇总(应收/实收/核销等)必须先调 get_metric 引用口径,口径为 TODO 时明确告知用户口径未定;",
                "3. 查数据用 run_sql:只查白名单表、写单层简单 SELECT;查不到或被护栏拒绝时如实告知,不得编造数字;",
                "4. 查询结果中已脱敏的列(****)保持脱敏呈现,不得尝试还原;",
                "5. 问题要求合计/总计/汇总时,必须执行对应的聚合 SQL 并给出该结果;禁止对已有多行结果心算求和,也不得因此省略合计;",
                "6. 数据异常(未来日期/空结果/口径外取值)不构成中断理由:照常执行查询、给出结果(含 0 或无数据),把异常作为附注说明;只有问题本身指代不清时才向用户澄清;",
                "7. 用中文回答,引用实体时给出其中文名和口径来源。");

        return ReActAgent.builder()
                .name("bill-data-agent")
                .sysPrompt(sysPrompt)
                .model(model)
                .toolkit(toolkit)
                .build();
    }
}
