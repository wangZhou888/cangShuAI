package com.cangshu.ai.gateway.engine.adapter.lc4j;

import com.cangshu.ai.gateway.config.AiGatewayProperties;
import com.cangshu.ai.gateway.engine.EngineChatChunk;
import com.cangshu.ai.gateway.engine.EngineChatCommand;
import com.cangshu.ai.gateway.engine.EngineChatResult;
import com.cangshu.ai.gateway.engine.adapter.StreamChatAdapter;
import com.cangshu.ai.gateway.engine.adapter.SyncChatAdapter;
import com.cangshu.common.constant.Constants;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.IdUtils;
import com.cangshu.common.utils.StringUtils;
import dev.langchain4j.data.image.Image;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.openai.OpenAiImageModel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.stream.Collectors;

@Slf4j
@Component
public class LangChain4jImageChatAdapter implements SyncChatAdapter, StreamChatAdapter {

    // Base64 体积需低于 SDK JSON 字符串的 2000 万字符上限。
    private static final int MAX_IMAGE_BYTES = 10 * 1024 * 1024;

    /**
     * 抓取厂商直链用：关掉自动跟随重定向，改由 {@link #downloadImage} 逐跳过地址校验，
     * 否则一个 302 就能把请求从公网地址带到 169.254.169.254。
     */
    private static final HttpClient IMAGE_FETCHER = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    /** 正常直链不需要跳转，多跳是绕开地址校验的常见手法，给个够用的上限即可 */
    private static final int MAX_REDIRECTS = 3;

    /** 生图本身已耗掉几十秒，抓取再慢也不该把整次调用拖过网关超时 */
    private static final int FETCH_TIMEOUT_SECONDS = 30;

    private final Path profile;
    private final AiGatewayProperties properties;

    public LangChain4jImageChatAdapter(@Value("${cangshu.profile:./uploadPath}") String profile,
                                       AiGatewayProperties properties) {
        this.profile = Path.of(profile);
        this.properties = properties;
    }

    @Override
    public EngineChatResult chat(EngineChatCommand command) {
        return generate(command, command.timeoutSeconds());
    }

    @Override
    public Flux<EngineChatChunk> stream(EngineChatCommand command) {
        // 生图接口一次返回整图，阻塞调用移出 SSE 线程，让网关心跳与取消仍能工作。
        return Mono.fromCallable(() -> generate(command, Math.max(1, properties.getStreamTimeoutSeconds())))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMapMany(result -> Flux.just(EngineChatChunk.delta(result.content()),
                        EngineChatChunk.done(result.promptTokens(), result.completionTokens(), result.totalTokens())));
    }

    private EngineChatResult generate(EngineChatCommand command, int timeoutSeconds) {
        OpenAiImageModel model = OpenAiImageModel.builder()
                .baseUrl(command.baseUrl())
                .apiKey(command.apiKey())
                .modelName(command.modelCode())
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .maxRetries(0)
                .build();
        String system = command.messages().stream()
                .filter(SystemMessage.class::isInstance)
                .map(message -> ((SystemMessage) message).text())
                .collect(Collectors.joining("\n"));
        String prompt = ((UserMessage) command.messages().getLast()).singleText();
        var response = model.generate(StringUtils.isBlank(system) ? prompt : system + "\n\n" + prompt, 1);
        if (response.content() == null || response.content().isEmpty()) {
            throw new ServiceException("模型未返回图片，请确认所选模型支持文生图接口");
        }
        if (Thread.currentThread().isInterrupted()) {
            throw new ServiceException("图片生成已停止");
        }
        String url = imageUrl(response.content().getFirst(), command.baseUrl());
        var usage = response.tokenUsage();
        return new EngineChatResult("![生成的图片](<" + url + ">)", null,
                usage == null ? null : usage.inputTokenCount(),
                usage == null ? null : usage.outputTokenCount(),
                usage == null ? null : usage.totalTokenCount());
    }

    private String imageUrl(Image image, String baseUrl) {
        if (StringUtils.isNotBlank(image.base64Data())) {
            return saveImage(image.base64Data());
        }
        URI url = image.url();
        if (url == null || !isHttp(url) || url.getHost() == null || url.getUserInfo() != null) {
            throw new ServiceException("模型未返回有效图片，请确认所选模型支持文生图接口");
        }
        String local = downloadImage(url, baseUrl);
        // 抓不下来时退回厂商直链：宁可这一轮凑合能看，也不因为抓取失败把已经花钱生成的图片判为报错。
        // 代价是这条直链会随厂商签名过期而失效，见 downloadImage 注释
        return local != null ? local : url.toASCIIString();
    }

    /**
     * 把厂商直链抓到本地，换成 {@code /profile/generated/...} 地址。
     * <p>
     * 直链不能直接进回答：生图厂商给的多是带签名的临时地址（DashScope 的 OSS 预签名 URL 约 24 小时过期，
     * 且走 oss-accelerate 这类全球加速域名，客户端 DNS 或网络稍有不达就显示不出来），
     * 而这条 markdown 会被写进会话历史——不落到本地，历史会话里的图迟早变成裂图。
     * 抓取失败一律返回 null 交由调用方退回直链，绝不让整次生图作废。
     */
    private String downloadImage(URI from, String baseUrl) {
        URI url = from;
        try {
            for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
                if (!downloadable(url, baseUrl)) {
                    log.info("[AI网关] 生图直链地址不适合服务端抓取，改用直链 url={}", url);
                    return null;
                }
                HttpResponse<InputStream> response = IMAGE_FETCHER.send(
                        HttpRequest.newBuilder(url).GET()
                                .timeout(Duration.ofSeconds(FETCH_TIMEOUT_SECONDS)).build(),
                        HttpResponse.BodyHandlers.ofInputStream());
                try (InputStream body = response.body()) {
                    int status = response.statusCode();
                    if (status >= 300 && status < 400) {
                        String location = response.headers().firstValue("Location").orElse(null);
                        // 相对跳转按当前地址解析，解析结果同样要再过一次 downloadable
                        url = StringUtils.isBlank(location) ? null : url.resolve(location);
                        continue;
                    }
                    if (status != 200) {
                        log.warn("[AI网关] 生图直链抓取失败，改用直链 url={}, status={}", url, status);
                        return null;
                    }
                    // 多读 1 字节即可判定越界，不必先把整份响应体咽进内存
                    byte[] bytes = body.readNBytes(MAX_IMAGE_BYTES + 1);
                    if (bytes.length > MAX_IMAGE_BYTES) {
                        log.warn("[AI网关] 生图直链超过 10MB，改用直链 url={}", url);
                        return null;
                    }
                    return writeImage(bytes);
                }
            }
            log.warn("[AI网关] 生图直链跳转次数超过 {}，改用直链 url={}", MAX_REDIRECTS, url);
            return null;
        } catch (Exception e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            log.warn("[AI网关] 生图直链抓取异常，改用直链 url={}, error={}", url, e.toString());
            return null;
        }
    }

    /**
     * 是否允许服务端去抓这个地址。地址来自厂商响应而非用户输入，但仍要防被厂商（或它前面的中转）
     * 拿去做内网探测，所以只有两类放行：与厂商 base-url 同源（我们本就把密钥发给了它，
     * 本地部署的生图服务也走这条路回读自己产出的图片），以及解析结果全为公网地址。
     * <p>
     * 校验与实际连接之间存在 DNS 重绑定的理论窗口（解析到公网、连接时换向内网地址），
     * 本实现不做连接层钉定；能改写厂商响应的攻击者已能决定回答正文，风险可接受。
     */
    boolean downloadable(URI url, String baseUrl) {
        if (url == null || !isHttp(url) || url.getHost() == null || url.getUserInfo() != null) {
            return false;
        }
        if (sameAuthority(url, baseUrl)) {
            return true;
        }
        try {
            for (InetAddress address : InetAddress.getAllByName(url.getHost())) {
                if (address.isLoopbackAddress() || address.isAnyLocalAddress() || address.isLinkLocalAddress()
                        || address.isSiteLocalAddress() || address.isMulticastAddress()) {
                    return false;
                }
            }
            return true;
        } catch (Exception e) {
            // 解析失败与内网地址同等对待：不抓，交给浏览器
            return false;
        }
    }

    private boolean sameAuthority(URI url, String baseUrl) {
        if (StringUtils.isBlank(baseUrl)) {
            return false;
        }
        try {
            URI vendor = URI.create(baseUrl);
            // 端口按协议补默认值：厂商把 base-url 写成 https://host 还是 https://host:443 不该影响同源判定
            return isHttp(vendor) && vendor.getHost() != null
                    && vendor.getHost().equalsIgnoreCase(url.getHost())
                    && effectivePort(vendor) == effectivePort(url);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private int effectivePort(URI url) {
        return url.getPort() >= 0 ? url.getPort() : ("https".equalsIgnoreCase(url.getScheme()) ? 443 : 80);
    }

    private boolean isHttp(URI url) {
        return "https".equalsIgnoreCase(url.getScheme()) || "http".equalsIgnoreCase(url.getScheme());
    }

    private String saveImage(String base64) {
        if (base64.length() > (MAX_IMAGE_BYTES + 2L) / 3 * 4) {
            throw new ServiceException("生成的图片超过 10MB，无法保存");
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(base64);
        } catch (IllegalArgumentException e) {
            throw new ServiceException("模型返回的图片编码无效");
        }
        if (bytes.length > MAX_IMAGE_BYTES) {
            throw new ServiceException("生成的图片超过 10MB，无法保存");
        }
        return writeImage(bytes);
    }

    private String writeImage(byte[] bytes) {
        String extension = imageExtension(bytes);
        String relative = "generated/" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"))
                + "/" + IdUtils.simpleUUID() + "." + extension;
        Path target = profile.resolve(relative);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, bytes, StandardOpenOption.CREATE_NEW);
        } catch (IOException e) {
            throw new ServiceException("生成的图片保存失败，请检查上传目录权限和磁盘空间");
        }
        return Constants.RESOURCE_PREFIX + "/" + relative;
    }

    private String imageExtension(byte[] bytes) {
        if (bytes.length >= 8 && bytes[0] == (byte) 0x89 && bytes[1] == 'P' && bytes[2] == 'N'
                && bytes[3] == 'G' && bytes[4] == 13 && bytes[5] == 10 && bytes[6] == 26 && bytes[7] == 10) {
            return "png";
        }
        if (bytes.length >= 3 && bytes[0] == (byte) 0xff && bytes[1] == (byte) 0xd8 && bytes[2] == (byte) 0xff) {
            return "jpg";
        }
        if (bytes.length >= 12 && "RIFF".equals(new String(bytes, 0, 4, StandardCharsets.US_ASCII))
                && "WEBP".equals(new String(bytes, 8, 4, StandardCharsets.US_ASCII))) {
            return "webp";
        }
        throw new ServiceException("模型返回的图片格式不支持，仅支持 PNG、JPEG、WebP");
    }
}
