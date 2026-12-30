package com.cangshu.framework.util;

import com.cangshu.common.utils.DateUtils;
import com.cangshu.common.utils.IpUtils;
import com.sun.management.OperatingSystemMXBean;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.io.Serial;
import java.io.Serializable;
import java.lang.management.ManagementFactory;
import java.lang.management.RuntimeMXBean;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * 服务器监控信息（纯 JDK MXBean 采集，无第三方依赖）。
 */
@Slf4j
@Getter
@Setter
public class Server implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final double GB = 1024 * 1024 * 1024.0;
    private static final double MB = 1024 * 1024.0;

    private Cpu cpu;

    private Mem mem;

    private Jvm jvm;

    private Sys sys;

    private List<SysFile> sysFiles;

    public Server() {
        copyTo();
    }

    private void copyTo() {
        OperatingSystemMXBean osBean = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();

        Cpu cpuInfo = new Cpu();
        cpuInfo.setCpuNum(osBean.getAvailableProcessors());
        double load = osBean.getCpuLoad();
        if (load < 0) {
            load = osBean.getProcessCpuLoad();
        }
        if (load < 0) {
            load = 0;
        }
        double used = Math.round(load * 10000) / 100.0;
        cpuInfo.setUsed(used);
        cpuInfo.setSys(0);
        cpuInfo.setWait(0);
        cpuInfo.setFree(Math.round((100 - used) * 100) / 100.0);
        cpuInfo.setTotal(100);
        this.cpu = cpuInfo;

        Mem memInfo = new Mem();
        long totalMemory = osBean.getTotalMemorySize();
        long freeMemory = osBean.getFreeMemorySize();
        long usedMemory = totalMemory - freeMemory;
        memInfo.setTotal(toGb(totalMemory));
        memInfo.setUsed(toGb(usedMemory));
        memInfo.setFree(toGb(freeMemory));
        memInfo.setUsage(percent(usedMemory, totalMemory));
        this.mem = memInfo;

        Runtime runtime = Runtime.getRuntime();
        RuntimeMXBean runtimeBean = ManagementFactory.getRuntimeMXBean();
        Jvm jvmInfo = new Jvm();
        jvmInfo.setTotal(toMb(runtime.totalMemory()));
        jvmInfo.setMax(toMb(runtime.maxMemory()));
        jvmInfo.setFree(toMb(runtime.freeMemory()));
        jvmInfo.setUsage(percent(runtime.totalMemory() - runtime.freeMemory(), runtime.totalMemory()));
        jvmInfo.setVersion(System.getProperty("java.version"));
        jvmInfo.setHome(System.getProperty("java.home"));
        jvmInfo.setName(runtimeBean.getVmName());
        jvmInfo.setStartTime(DateUtils.format(LocalDateTime.ofInstant(
                Instant.ofEpochMilli(runtimeBean.getStartTime()), ZoneId.systemDefault())));
        jvmInfo.setRunTime(duration(runtimeBean.getUptime()));
        jvmInfo.setInputArgs(String.join(" ", runtimeBean.getInputArguments()));
        this.jvm = jvmInfo;

        Sys sysInfo = new Sys();
        sysInfo.setComputerName(IpUtils.getHostName());
        sysInfo.setComputerIp(IpUtils.getHostIp());
        sysInfo.setUserDir(System.getProperty("user.dir"));
        sysInfo.setOsName(System.getProperty("os.name"));
        sysInfo.setOsArch(System.getProperty("os.arch"));
        sysInfo.setOsVersion(System.getProperty("os.version"));
        this.sys = sysInfo;

        List<SysFile> files = new ArrayList<>();
        for (File root : File.listRoots()) {
            SysFile sysFile = new SysFile();
            sysFile.setDirName(root.getPath());
            sysFile.setSysTypeName("本地磁盘");
            sysFile.setTypeName(root.getPath().contains(":") ? "本地固定磁盘 (" + root.getPath() + ")" : "本地磁盘");
            long total = root.getTotalSpace();
            long free = root.getFreeSpace();
            long usedSpace = total - free;
            sysFile.setTotal(toGb(total));
            sysFile.setFree(toGb(free));
            sysFile.setUsed(toGb(usedSpace));
            sysFile.setUsage(percent(usedSpace, total));
            files.add(sysFile);
        }
        this.sysFiles = files;
    }

    private String toGb(long bytes) {
        return String.format("%.1f GB", bytes / GB);
    }

    private String toMb(long bytes) {
        return String.format("%.1f MB", bytes / MB);
    }

    private double percent(long used, long total) {
        if (total <= 0) {
            return 0;
        }
        return Math.round((double) used / total * 10000) / 100.0;
    }

    private String duration(long millis) {
        long days = millis / (24 * 3600 * 1000);
        long hours = millis % (24 * 3600 * 1000) / (3600 * 1000);
        long minutes = millis % (3600 * 1000) / (60 * 1000);
        StringBuilder builder = new StringBuilder();
        if (days > 0) {
            builder.append(days).append("天");
        }
        if (hours > 0) {
            builder.append(hours).append("小时");
        }
        builder.append(minutes).append("分钟");
        return builder.toString();
    }

    /** CPU 信息 */
    @Getter
    @Setter
    public static class Cpu implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /** 核心数 */
        private int cpuNum;

        /** 总占用率 % */
        private double total;

        /** 系统占用率 % */
        private int sys;

        /** 用户占用率 % */
        private double used;

        /** 等待率 % */
        private int wait;

        /** 空闲率 % */
        private double free;
    }

    /** 物理内存信息 */
    @Getter
    @Setter
    public static class Mem implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private String total;

        private String used;

        private String free;

        /** 使用率 % */
        private double usage;
    }

    /** JVM 信息 */
    @Getter
    @Setter
    public static class Jvm implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /** 当前堆总量 */
        private String total;

        /** 最大堆 */
        private String max;

        /** 空闲 */
        private String free;

        /** 版本 */
        private String version;

        /** 安装路径 */
        private String home;

        /** VM 名称 */
        private String name;

        /** 启动时间 */
        private String startTime;

        /** 运行时长 */
        private String runTime;

        /** 使用率 % */
        private double usage;

        /** 启动参数 */
        private String inputArgs;
    }

    /** 系统信息 */
    @Getter
    @Setter
    public static class Sys implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /** 主机名 */
        private String computerName;

        /** 主机 IP */
        private String computerIp;

        /** 项目路径 */
        private String userDir;

        /** 操作系统 */
        private String osName;

        /** 系统架构 */
        private String osArch;

        /** 系统版本 */
        private String osVersion;
    }

    /** 磁盘信息 */
    @Getter
    @Setter
    public static class SysFile implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /** 盘符路径 */
        private String dirName;

        /** 盘符类型 */
        private String sysTypeName;

        /** 文件系统 */
        private String typeName;

        /** 总大小 */
        private String total;

        /** 剩余大小 */
        private String free;

        /** 已使用 */
        private String used;

        /** 使用率 % */
        private double usage;
    }
}