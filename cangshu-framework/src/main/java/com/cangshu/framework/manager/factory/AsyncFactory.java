package com.cangshu.framework.manager.factory;

import com.cangshu.common.utils.DateUtils;
import com.cangshu.common.utils.IpUtils;
import com.cangshu.common.utils.ServletUtils;
import com.cangshu.common.utils.SpringUtils;
import com.cangshu.common.utils.UserAgentUtils;
import com.cangshu.system.domain.SysLogininfor;
import com.cangshu.system.domain.SysOperLog;
import com.cangshu.system.service.ISysLogininforService;
import com.cangshu.system.service.ISysOperLogService;
import jakarta.servlet.http.HttpServletRequest;

/**
 * 异步工厂：在主线程抓取请求上下文，异步线程中落库（虚拟线程无请求上下文继承）。
 */
public final class AsyncFactory {

    private AsyncFactory() {
    }

    /**
     * 记录登录日志。
     *
     * @param username 登录账号
     * @param status   0 成功 / 1 失败
     * @param message  提示信息
     */
    public static Runnable recordLogininfor(String username, String status, String message) {
        HttpServletRequest request = ServletUtils.getRequest();
        final String ip = request != null ? IpUtils.getIpAddr(request) : "";
        final String userAgent = request != null ? request.getHeader("User-Agent") : null;
        return () -> {
            SysLogininfor logininfor = new SysLogininfor();
            logininfor.setUserName(username);
            logininfor.setIpaddr(ip);
            logininfor.setLoginLocation(location(ip));
            logininfor.setBrowser(UserAgentUtils.getBrowser(userAgent));
            logininfor.setOs(UserAgentUtils.getOs(userAgent));
            logininfor.setStatus(status);
            logininfor.setMsg(message);
            logininfor.setLoginTime(DateUtils.now());
            SpringUtils.getBean(ISysLogininforService.class).insertLogininfor(logininfor);
        };
    }

    /** 记录操作日志 */
    public static Runnable recordOper(SysOperLog operLog) {
        return () -> SpringUtils.getBean(ISysOperLogService.class).insertOperLog(operLog);
    }

    private static String location(String ip) {
        if (ip == null || ip.isBlank()) {
            return "";
        }
        return IpUtils.internalIp(ip) ? "内网IP" : "外网IP";
    }
}