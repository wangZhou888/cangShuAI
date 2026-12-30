package com.cangshu.common.constant;

/**
 * 定时任务常量。
 */
public interface ScheduleConstants {

    /** 任务类名（存入 JobDataMap 的 key） */
    String TASK_CLASS_NAME = "TASK_CLASS_NAME";

    /** 任务名称（存入 JobDataMap 的 key，任务日志用） */
    String TASK_JOB_NAME = "TASK_JOB_NAME";

    /** 调用目标字符串（如 cangshuTask.run('abc')） */
    String TASK_PROPERTIES = "TASK_PROPERTIES";

    /** 默认（同 Quartz 语义） */
    String MISFIRE_DEFAULT = "0";
    /** 立即触发执行 */
    String MISFIRE_IGNORE_MISFIRES = "1";
    /** 触发一次执行 */
    String MISFIRE_FIRE_AND_PROCEED = "2";
    /** 不触发立即执行 */
    String MISFIRE_DO_NOTHING = "3";

    /** 任务状态 */
    enum Status {
        /** 正常 */
        NORMAL("0"),
        /** 暂停 */
        PAUSE("1");

        private final String value;

        Status(String value) {
            this.value = value;
        }

        public String getValue() {
            return value;
        }
    }
}