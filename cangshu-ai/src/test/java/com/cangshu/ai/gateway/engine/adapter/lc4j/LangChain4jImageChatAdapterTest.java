package com.cangshu.ai.gateway.engine.adapter.lc4j;

import com.cangshu.ai.gateway.config.AiGatewayProperties;
import com.cangshu.ai.gateway.engine.EngineChatChunk;
import com.cangshu.ai.gateway.engine.EngineChatCommand;
import com.cangshu.ai.gateway.engine.EngineChatResult;
import com.cangshu.ai.gateway.tool.AgentTool;
import com.cangshu.common.exception.ServiceException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import reactor.core.publisher.Flux;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class LangChain4jImageChatAdapterTest {

    private static final int MAX_IMAGE_BYTES = 10 * 1024 * 1024;
    private static final Duration WAIT = Duration.ofSeconds(30);
    private static final String PROMPT = "画一只正在看书的仓鼠";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @TempDir
    Path profile;

    private final List<RecordedRequest> requests = new CopyOnWriteArrayList<>();
    private final AtomicInteger imageFetches = new AtomicInteger();
    private HttpServer server;
    private ExecutorService executor;
    private LangChain4jImageChatAdapter adapter;
    private byte[] png;
    private volatile byte[] vendorBody;
    private volatile int vendorStatus = 200;

    /** 厂商直链的抓取响应（路径 -> 响应），未登记的路径一律 404 */
    private final Map<String, FetchResponse> fetchResponses = new ConcurrentHashMap<>();

    @BeforeEach
    void setUp() throws IOException {
        png = rasterImage("png");
        respondWithImage(Map.of("b64_json", Base64.getEncoder().encodeToString(png)), true);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        executor = Executors.newCachedThreadPool();
        server.setExecutor(executor);
        server.createContext("/", this::handleRequest);
        server.start();

        AiGatewayProperties properties = new AiGatewayProperties();
        properties.setStreamTimeoutSeconds(30);
        adapter = new LangChain4jImageChatAdapter(profile.toString(), properties);
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    @ParameterizedTest(name = "sync saves {0} bytes and returns image usage")
    @MethodSource("supportedImages")
    void syncSavesBase64ImageAndReturnsMarkdownAndUsage(String extension, byte[] image) throws IOException {
        respondWithImage(Map.of("b64_json", Base64.getEncoder().encodeToString(image)), true);

        EngineChatResult result = adapter.chat(command());

        assertSavedImage(result.content(), image, extension);
        assertEquals(7, result.promptTokens());
        assertEquals(11, result.completionTokens());
        assertEquals(18, result.totalTokens());
        JsonNode request = onlyGenerationRequest();
        assertEquals(PROMPT, request.get("prompt").asText());
        assertEquals("test-image-model", request.get("model").asText());
        assertEquals(1, request.get("n").asInt());
    }

    @ParameterizedTest(name = "stream usage present: {0}")
    @ValueSource(booleans = {true, false})
    void streamIsLazyAndEmitsDeltaThenDoneOnBoundedElastic(boolean withUsage) throws IOException {
        respondWithImage(Map.of("b64_json", Base64.getEncoder().encodeToString(png)), withUsage);
        Thread caller = Thread.currentThread();
        AtomicReference<Thread> emissionThread = new AtomicReference<>();

        Flux<EngineChatChunk> stream = adapter.stream(command());
        assertTrue(requests.isEmpty(), "Creating a stream must not call the vendor before subscription");
        assertNoSavedFiles();
        List<EngineChatChunk> chunks = stream
                .doOnNext(chunk -> emissionThread.compareAndSet(null, Thread.currentThread()))
                .collectList().block(WAIT);

        assertNotNull(chunks);
        assertEquals(2, chunks.size());
        EngineChatChunk delta = chunks.getFirst();
        assertFalse(delta.done());
        assertNull(delta.promptTokens());
        assertNull(delta.completionTokens());
        assertNull(delta.totalTokens());
        assertSavedImage(delta.delta(), png, "png");
        assertEquals(EngineChatChunk.done(withUsage ? 7 : null, withUsage ? 11 : null, withUsage ? 18 : null),
                chunks.getLast());
        assertNotNull(emissionThread.get());
        assertNotSame(caller, emissionThread.get());
        assertTrue(emissionThread.get().getName().toLowerCase(Locale.ROOT).contains("boundedelastic"),
                "Image generation must not run on the subscribing SSE thread");
        onlyGenerationRequest();
    }

    @Test
    void requestUsesSystemAndLatestUserButOmitsChatOptionsToolsAndHistory() {
        AgentTool tool = mock(AgentTool.class);
        List<ChatMessage> messages = List.of(
                SystemMessage.from("请使用水彩风格"),
                SystemMessage.from("使用暖色调"),
                UserMessage.from("old-user-message-must-not-leak"),
                AiMessage.from("old-assistant-message-must-not-leak"),
                UserMessage.from(PROMPT));

        adapter.chat(command(messages, List.of(tool)));

        JsonNode request = onlyGenerationRequest();
        assertEquals("test-image-model", request.get("model").asText());
        assertEquals("请使用水彩风格\n使用暖色调\n\n" + PROMPT, request.get("prompt").asText());
        assertEquals(1, request.get("n").asInt());
        for (String field : List.of("messages", "tools", "tool_choice", "temperature", "max_tokens", "stream")) {
            assertFalse(request.has(field), "Image requests must not contain chat field: " + field);
        }
        assertFalse(requests.getFirst().body().contains("old-user-message-must-not-leak"));
        assertFalse(requests.getFirst().body().contains("old-assistant-message-must-not-leak"));
        verifyNoInteractions(tool);
    }

    @Test
    void keepsSameHostUrlWhenServerCannotServeItAndKeepsMissingUsageNull() throws IOException {
        // 厂商同源地址允许抓取（本地部署的生图服务就靠这条路回读自己产出的图片），
        // 但这里让它 404：抓取失败只该退回首串直链，不该把已经花钱生成的图片判成错误
        String url = "http://127.0.0.1:" + server.getAddress().getPort()
                + "/returned-image.png?signature=local-test";
        respondWithImage(Map.of("url", url), false);

        EngineChatResult result = adapter.chat(command());

        assertEquals("![生成的图片](<" + url + ">)", result.content());
        assertNull(result.promptTokens());
        assertNull(result.completionTokens());
        assertNull(result.totalTokens());
        assertEquals(1, imageFetches.get());
        assertEquals(1, generationRequests().size());
        assertNoSavedFiles();
    }

    @Test
    void fetchesSameHostUrlAndSavesItAsProfileImage() throws IOException {
        String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/returned-image.png";
        respondWithImage(Map.of("url", url), true);
        vendorServesImage(png);

        EngineChatResult result = adapter.chat(command());

        assertSavedImage(result.content(), png, "png");
        assertEquals(1, imageFetches.get(), "Same-host URLs must be persisted before they expire");
        assertEquals(1, generationRequests().size());
    }

    @Test
    void followsRedirectOnSameHostAndSavesTargetImage() throws IOException {
        String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/returned-image.png";
        respondWithImage(Map.of("url", url), false);
        serve("/returned-image.png", new FetchResponse(302, "/redirected-image.png", null));
        serve("/redirected-image.png", new FetchResponse(200, null, png));

        assertSavedImage(adapter.chat(command()).content(), png, "png");
        assertEquals(2, imageFetches.get());
    }

    @Test
    void rejectsRedirectAwayFromTheVendorAndKeepsOriginalUrl() throws IOException {
        String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/returned-image.png";
        respondWithImage(Map.of("url", url), false);
        // 跳出到别的回环地址：首跳同源放行，跳转目标不再同源，也不该放行内网
        serve("/returned-image.png", new FetchResponse(302,
                "http://127.0.0.2:" + server.getAddress().getPort() + "/returned-image.png", null));

        EngineChatResult result = adapter.chat(command());

        assertEquals("![生成的图片](<" + url + ">)", result.content());
        assertEquals(1, imageFetches.get(), "跳转目标不再同源，不该再发第二次请求");
        assertNoSavedFiles();
    }

    @Test
    void keepsFetchedUrlWhenBodyIsNotSupportedImage() throws IOException {
        String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/returned-image.png";
        respondWithImage(Map.of("url", url), false);
        serve("/returned-image.png", new FetchResponse(200, null, "not an image".getBytes(StandardCharsets.UTF_8)));

        EngineChatResult result = adapter.chat(command());

        assertEquals("![生成的图片](<" + url + ">)", result.content());
        assertEquals(1, imageFetches.get());
        assertNoSavedFiles();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "http://127.0.0.2:%d/returned-image.png",
            "http://localhost:%d/returned-image.png",
            "http://[::1]:%d/returned-image.png"
    })
    void doesNotFetchSamePortUrlOfAnotherInternalHost(String urlTemplate) throws IOException {
        // 同源只看主机名：换一台机器即便端口相同也不再可信，回环/内网一律不抓，交回浏览器
        String url = urlTemplate.formatted(server.getAddress().getPort());
        respondWithImage(Map.of("url", url), false);
        vendorServesImage(png);

        EngineChatResult result = adapter.chat(command());

        assertEquals("![生成的图片](<" + url + ">)", result.content());
        assertEquals(0, imageFetches.get());
        assertNoSavedFiles();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"data\":[]}",
            "{\"data\":[{}]}",
            "{\"data\":[{\"b64_json\":\"\"}]}"
    })
    void rejectsEmptyResultsAndImages(String response) throws IOException {
        vendorBody = response.getBytes(StandardCharsets.UTF_8);

        assertRejected("未返回");
    }

    @ParameterizedTest
    @ValueSource(strings = {"not-base64!", "a", "a==="})
    void rejectsInvalidBase64(String base64) throws IOException {
        respondWithImage(Map.of("b64_json", base64), true);

        assertRejected("图片编码无效");
    }

    @ParameterizedTest
    @ValueSource(strings = {"not an image", "<svg xmlns=\"http://www.w3.org/2000/svg\"/>", "GIF89a", "RIFF0000WAVE"})
    void rejectsDecodedNonImageOrUnsupportedFormat(String content) throws IOException {
        respondWithImage(Map.of("b64_json", Base64.getEncoder()
                .encodeToString(content.getBytes(StandardCharsets.UTF_8))), true);

        assertRejected("仅支持 PNG、JPEG、WebP");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "file:///generated.png",
            "ftp://127.0.0.1:%d/generated.png",
            "data:image/png;base64,iVBORw0KGgo=",
            "javascript:alert(1)",
            "/generated.png",
            "//127.0.0.1:%d/generated.png",
            "http:/generated.png",
            "https:/generated.png",
            "http://user:password@127.0.0.1:%d/generated.png",
            "https://user@127.0.0.1:%d/generated.png"
    })
    void rejectsUnsafeUrlsWithoutFetchingThem(String urlTemplate) throws IOException {
        String url = urlTemplate.formatted(server.getAddress().getPort());
        respondWithImage(Map.of("url", url), false);

        assertRejected("未返回有效图片");
        assertEquals(0, imageFetches.get());
    }

    @ParameterizedTest(name = "rejects image exceeding 10 MiB by {0} bytes")
    @ValueSource(ints = {1, 4})
    void rejectsOversizedImagesBeforeSaving(int extraBytes) throws IOException {
        // +1 shares the boundary's base64 length; +4 exceeds it, exercising both size guards.
        byte[] oversized = Arrays.copyOf(png, MAX_IMAGE_BYTES + extraBytes);
        respondWithImage(Map.of("b64_json", Base64.getEncoder().encodeToString(oversized)), false);

        assertRejected("超过 10MB");
    }

    @Test
    void streamPropagatesServiceExceptionWithoutDeltaOrDoneForEmptyResult() throws IOException {
        respond(200, Map.of("data", List.of()));
        AtomicInteger chunks = new AtomicInteger();

        ServiceException error = assertThrows(ServiceException.class, () -> adapter.stream(command())
                .doOnNext(chunk -> chunks.incrementAndGet()).blockLast(WAIT));

        assertTrue(error.getMessage().contains("未返回图片"));
        assertEquals(0, chunks.get());
        onlyGenerationRequest();
        assertNoSavedFiles();
    }

    @Test
    void doesNotRetryFailedVendorRequest() throws IOException {
        respond(500, Map.of("error", Map.of("message", "local vendor failure", "type", "server_error")));

        assertThrows(RuntimeException.class, () -> adapter.chat(command()));

        onlyGenerationRequest();
        assertNoSavedFiles();
    }

    private EngineChatCommand command() {
        return command(List.of(UserMessage.from(PROMPT)), List.of());
    }

    private EngineChatCommand command(List<ChatMessage> messages, List<AgentTool> tools) {
        return new EngineChatCommand("http://127.0.0.1:" + server.getAddress().getPort() + "/v1",
                "test-image-key", "test-image-model", "image-request-1", messages,
                0.7, 256, null, 30, tools, null, "image", "test-vendor");
    }

    private void respondWithImage(Map<String, String> image, boolean withUsage) {
        Map<String, Object> response = new HashMap<>();
        response.put("created", 1700000000L);
        response.put("data", List.of(image));
        if (withUsage) {
            response.put("usage", Map.of("input_tokens", 7, "output_tokens", 11, "total_tokens", 18));
        }
        respond(200, response);
    }

    private void respond(int status, Map<String, ?> response) {
        vendorStatus = status;
        vendorBody = JSON.writeValueAsBytes(response);
    }

    private void handleRequest(HttpExchange exchange) throws IOException {
        try (exchange) {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            requests.add(new RecordedRequest(exchange.getRequestMethod(), exchange.getRequestURI().toString(),
                    exchange.getRequestHeaders().getFirst("Authorization"),
                    exchange.getRequestHeaders().getFirst("Content-Type"), body));
            if (!"/v1/images/generations".equals(exchange.getRequestURI().getPath())) {
                imageFetches.incrementAndGet();
                respondToImageFetch(exchange);
                return;
            }
            byte[] response = vendorBody;
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
            exchange.sendResponseHeaders(vendorStatus, response.length);
            exchange.getResponseBody().write(response);
        }
    }

    private void respondToImageFetch(HttpExchange exchange) throws IOException {
        FetchResponse fetch = fetchResponses.get(exchange.getRequestURI().getPath());
        if (fetch == null) {
            exchange.sendResponseHeaders(404, -1);
            return;
        }
        if (fetch.location() != null) {
            exchange.getResponseHeaders().set("Location", fetch.location());
            exchange.sendResponseHeaders(fetch.status(), -1);
            return;
        }
        byte[] body = fetch.body() == null ? new byte[0] : fetch.body();
        exchange.getResponseHeaders().set("Content-Type", "image/png");
        exchange.sendResponseHeaders(fetch.status(), body.length);
        exchange.getResponseBody().write(body);
    }

    private void vendorServesImage(byte[] image) {
        serve("/returned-image.png", new FetchResponse(200, null, image));
    }

    private void serve(String path, FetchResponse response) {
        fetchResponses.put(path, response);
    }

    private List<RecordedRequest> generationRequests() {
        return requests.stream().filter(request -> "/v1/images/generations".equals(request.path())).toList();
    }

    private JsonNode onlyGenerationRequest() {
        assertEquals(1, generationRequests().size(), "Expected exactly one vendor call and no retry");
        RecordedRequest request = generationRequests().getFirst();
        assertEquals("POST", request.method());
        assertEquals("/v1/images/generations", request.path());
        assertEquals("Bearer test-image-key", request.authorization());
        assertNotNull(request.contentType());
        assertTrue(request.contentType().startsWith("application/json"));
        return JSON.readTree(request.body());
    }

    private void assertRejected(String messageFragment) throws IOException {
        ServiceException error = assertThrows(ServiceException.class, () -> adapter.chat(command()));
        assertTrue(error.getMessage().contains(messageFragment), error.getMessage());
        onlyGenerationRequest();
        assertNoSavedFiles();
    }

    private void assertSavedImage(String markdown, byte[] expected, String extension) throws IOException {
        assertNotNull(markdown);
        Matcher matcher = Pattern.compile("!\\[生成的图片]\\(</profile/(generated/\\d{4}/\\d{2}/\\d{2}/"
                + "[A-Za-z0-9_-]{22}\\." + extension + ")>\\)").matcher(markdown);
        assertTrue(matcher.matches(), "Expected a generated profile image in Markdown: " + markdown);
        Path saved = profile.resolve(matcher.group(1)).normalize();
        assertTrue(saved.startsWith(profile.normalize()));
        assertArrayEquals(expected, Files.readAllBytes(saved));
        try (Stream<Path> files = Files.walk(profile)) {
            assertEquals(List.of(saved), files.filter(Files::isRegularFile).toList());
        }
    }

    private void assertNoSavedFiles() throws IOException {
        try (Stream<Path> files = Files.walk(profile)) {
            assertEquals(0L, files.filter(Files::isRegularFile).count());
        }
    }

    private static Stream<Arguments> supportedImages() throws IOException {
        // Small WebP fixture; the JDK supplies PNG/JPEG writers but no WebP writer.
        byte[] webp = Base64.getDecoder().decode("UklGRiIAAABXRUJQVlA4IBYAAAAwAQCdASoBAAEADsD+JaQAA3AAAAAA");
        return Stream.of(Arguments.of("png", rasterImage("png")),
                Arguments.of("jpg", rasterImage("jpeg")), Arguments.of("webp", webp));
    }

    private static byte[] rasterImage(String format) throws IOException {
        BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, 0x336699);
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            if (!ImageIO.write(image, format, output)) {
                throw new IllegalStateException("No JDK image writer for " + format);
            }
            return output.toByteArray();
        }
    }

    private record RecordedRequest(String method, String path, String authorization, String contentType, String body) {
    }

    private record FetchResponse(int status, String location, byte[] body) {
    }
}
