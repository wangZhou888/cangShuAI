package com.cangshu.admin.controller.ai;

import com.cangshu.ai.gateway.dto.GatewayChatEvent;
import com.cangshu.ai.gateway.dto.GatewayChatRequest;
import com.cangshu.ai.gateway.dto.GatewayChatResponse;
import com.cangshu.ai.gateway.dto.GatewayChatStopRequest;
import com.cangshu.ai.service.AiGatewayService;
import com.cangshu.common.core.controller.BaseController;
import com.cangshu.common.core.domain.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

/**
 * AI统一调用网关Controller
 */
@Tag(name = "AI调用网关", description = "LangChain4j 引擎统一模型调用网关")
@RestController
@RequestMapping("/ai/gateway")
public class AiGatewayController extends BaseController {

    @Resource
    private AiGatewayService aiGatewayService;

    @PreAuthorize("@ss.hasPermi('ai:gateway:chat')")
    @Operation(summary = "网关对话调用（自动路由密钥、负载均衡、熔断故障转移并记录调用日志）")
    @PostMapping("/chat")
    public R<GatewayChatResponse> chat(@Valid @RequestBody GatewayChatRequest request) {
        return R.ok(aiGatewayService.chat(request));
    }

    @PreAuthorize("@ss.hasPermi('ai:gateway:stream')")
    @Operation(summary = "网关流式对话调用（SSE 增量输出，路由与熔断策略同同步，末尾 done 事件携带 token 用量）")
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<GatewayChatEvent> stream(@Valid @RequestBody GatewayChatRequest request) {
        return aiGatewayService.streamChat(request);
    }

    @PreAuthorize("@ss.hasPermi('ai:gateway:stream')")
    @Operation(summary = "停止流式对话（仅用户主动点停止时调用：取消服务端生成并把已输出部分写入会话历史）")
    @PostMapping("/chat/stop")
    public R<Boolean> stop(@Valid @RequestBody GatewayChatStopRequest request) {
        return R.ok(aiGatewayService.stopStream(request.getRequestId()));
    }
}
