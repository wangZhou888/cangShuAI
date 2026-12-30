package com.cangshu.admin.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * springdoc OpenAPI 文档配置。
 * 增强 UI 由 Knife4j 提供，访问地址：/doc.html（内置 swagger-ui 已在 application.yml 中关闭）。
 */
@Configuration
public class OpenApiConfig {

    /** 全局鉴权方案名，与前端请求头 Authorization 对应 */
    private static final String SECURITY_SCHEME = "Authorization";

    @Bean
    public OpenAPI cangshuOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Cangshu-AI 管理系统 API")
                        .description("Spring Boot 4 + MyBatis-Flex + JDK 25")
                        .version("1.0.0")
                        .contact(new Contact().name("cangshu")))
                // JWT Bearer：在 Knife4j 的“Authorize”里填入登录返回的 token，即可调试受保护接口
                .components(new Components().addSecuritySchemes(SECURITY_SCHEME,
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME));
    }
}
