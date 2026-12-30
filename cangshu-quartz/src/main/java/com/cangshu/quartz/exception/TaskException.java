package com.cangshu.quartz.exception;

import java.io.Serial;

/**
 * 定时任务异常。
 */
public class TaskException extends Exception {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Code code;

    public TaskException(String message) {
        super(message);
        this.code = Code.FAIL;
    }

    public TaskException(String message, Code code) {
        super(message);
        this.code = code;
    }

    public Code getCode() {
        return code;
    }

    public enum Code {
        /** 任务不存在 */
        NOT_FOUND,
        /** 调度失败 */
        SCHEDULE_FAIL,
        /** 调用目标异常 */
        INVOKE_FAIL,
        /** 通用失败 */
        FAIL
    }
}