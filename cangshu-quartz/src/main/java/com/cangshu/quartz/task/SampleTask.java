package com.cangshu.quartz.task;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 示例任务：演示无参 / 单参 / 多参调用目标的写法。
 */
@Slf4j
@Component("sampleTask")
public class SampleTask {

    /** 无参任务：sampleTask.run() */
    public void run() {
        log.info("执行无参示例任务");
    }

    /** 单参任务：sampleTask.run('cangshu') */
    public void run(String params) {
        log.info("执行单参示例任务，参数：{}", params);
    }

    /** 多参任务：sampleTask.runMultiple('cangshu', true, 100L, 3.14D) */
    public void runMultiple(String text, Boolean flag, Long count, Double ratio) {
        log.info("执行多参示例任务，参数：text={}, flag={}, count={}, ratio={}", text, flag, count, ratio);
    }
}