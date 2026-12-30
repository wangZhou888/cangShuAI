package com.cangshu.ai.gateway.tool;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * agent 工具注册表：Spring 自动收集全部 {@link AgentTool} bean，
 * 网关按配置（cangshu.ai.gateway.tools.enabled）决定是否随请求下发。
 * 新增工具只需实现 AgentTool 并注册为 @Component。
 */
@Component
public class ToolRegistry {

    private final List<AgentTool> tools;
    private final Map<String, AgentTool> byName;

    public ToolRegistry(List<AgentTool> tools) {
        this.tools = List.copyOf(tools);
        this.byName = this.tools.stream().collect(Collectors.toMap(AgentTool::name, Function.identity()));
    }

    /** 全部已注册工具（下发给模型的顺序即注册顺序） */
    public List<AgentTool> enabledTools() {
        return tools;
    }

    /** 按名查找，未注册返回 null（调用方负责优雅降级） */
    public AgentTool find(String name) {
        return name == null ? null : byName.get(name);
    }
}
