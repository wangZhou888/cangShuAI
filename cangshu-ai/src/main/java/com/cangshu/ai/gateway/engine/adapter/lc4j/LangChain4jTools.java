package com.cangshu.ai.gateway.engine.adapter.lc4j;

import com.cangshu.ai.gateway.tool.AgentTool;
import dev.langchain4j.agent.tool.ToolSpecification;

import java.util.ArrayList;
import java.util.List;

/**
 * 中立 AgentTool -> LangChain4j 工具规格桥接（手动 tool_calls 循环用）。
 * 参数 schema 本身就是 LangChain4j 的 JsonObjectSchema，直接透出；
 * 执行与记账在适配器里走 {@link com.cangshu.ai.gateway.tool.ToolCallRecorder}。
 */
public final class LangChain4jTools {

    private LangChain4jTools() {
    }

    public static List<ToolSpecification> toSpecifications(List<AgentTool> tools) {
        List<ToolSpecification> specs = new ArrayList<>(tools.size());
        for (AgentTool tool : tools) {
            specs.add(ToolSpecification.builder()
                    .name(tool.name())
                    .description(tool.description())
                    .parameters(tool.paramSchema())
                    .build());
        }
        return specs;
    }
}
