package com.cangshu.framework.aspectj;

import com.cangshu.common.utils.JsonUtils;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LogAspectTest {

    private final LogAspect aspect = new LogAspect();
    private final JoinPoint joinPoint = mock(JoinPoint.class);
    private final MethodSignature signature = mock(MethodSignature.class);

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void queryParametersAreEscapedAndSensitiveValuesAreMasked() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("note", "quote\" slash\\ newline\n");
        request.setParameter("oldPassword", "old-secret");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        String json = requestParams(new String[0]);
        JsonNode params = JsonUtils.getMapper().readTree(json);

        assertEquals("quote\" slash\\ newline\n", params.get("note").asString());
        assertEquals("******", params.get("oldPassword").asString());
        assertFalse(json.contains("old-secret"));
    }

    @Test
    void nestedRequestFieldsAndArrayElementsAreMasked() {
        when(joinPoint.getArgs()).thenReturn(new Object[]{Map.of(
                "payload", Map.of("password", "password-secret", "name", "alice"),
                "items", List.of(Map.of("apiKey", "api-key-secret"))
        )});
        when(signature.getParameterNames()).thenReturn(new String[]{"body"});
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));

        String json = requestParams(new String[0]);
        JsonNode params = JsonUtils.getMapper().readTree(json);

        assertEquals("******", params.get("body").get("payload").get("password").asString());
        assertEquals("alice", params.get("body").get("payload").get("name").asString());
        assertEquals("******", params.get("body").get("items").get(0).get("apiKey").asString());
        assertFalse(json.contains("password-secret"));
        assertFalse(json.contains("api-key-secret"));
    }

    @Test
    void explicitlyExcludedParametersAreNotSaved() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("password", "secret");
        request.setParameter("username", "alice");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        String json = requestParams(new String[]{"password"});
        JsonNode params = JsonUtils.getMapper().readTree(json);

        assertFalse(params.has("password"));
        assertEquals("alice", params.get("username").asString());
    }

    private String requestParams(String[] excludedNames) {
        return ReflectionTestUtils.invokeMethod(aspect, "requestParams", joinPoint, signature, excludedNames);
    }
}
