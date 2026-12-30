package com.cangshu;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 启动入口。
 */
@SpringBootApplication
@MapperScan({"com.cangshu.system.mapper", "com.cangshu.quartz.mapper", "com.cangshu.generator.mapper", "com.cangshu.ai.mapper"})
public class CangshuApplication {

    static void main(String[] args) {
        SpringApplication.run(CangshuApplication.class, args);
    }
}