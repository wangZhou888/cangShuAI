package com.cangshu.quartz.util;

import com.cangshu.common.utils.SpringUtils;
import com.cangshu.common.utils.StringUtils;
import com.cangshu.quartz.domain.SysJob;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.LinkedList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 任务调用工具：解析 "beanName.method('参数', 123L)" 并反射执行。
 */
public final class JobInvokeUtil {

    private static final Pattern PARAM_SEPARATOR = Pattern.compile(",(?=([^\"']*[\"'][^\"']*[\"'])*[^\"']*$)");

    private JobInvokeUtil() {
    }

    public static void invokeMethod(SysJob sysJob) throws Exception {
        String invokeTarget = sysJob.getInvokeTarget();
        String beanName = getBeanName(invokeTarget);
        String methodName = getMethodName(invokeTarget);
        List<Object[]> methodParams = getMethodParams(invokeTarget);
        if (!isValidClassName(beanName)) {
            Object bean = SpringUtils.getBean(beanName);
            invokeMethod(bean, methodName, methodParams);
        } else {
            Object bean = Class.forName(beanName).getDeclaredConstructor().newInstance();
            invokeMethod(bean, methodName, methodParams);
        }
    }

    private static void invokeMethod(Object bean, String methodName, List<Object[]> methodParams)
            throws NoSuchMethodException, IllegalAccessException, InvocationTargetException {
        if (methodParams != null && !methodParams.isEmpty()) {
            Class<?>[] parameterTypes = new Class<?>[methodParams.size()];
            Object[] arguments = new Object[methodParams.size()];
            for (int i = 0; i < methodParams.size(); i++) {
                Object[] parameter = methodParams.get(i);
                parameterTypes[i] = (Class<?>) parameter[1];
                arguments[i] = parameter[0];
            }
            Method method = bean.getClass().getDeclaredMethod(methodName, parameterTypes);
            method.setAccessible(true);
            method.invoke(bean, arguments);
        } else {
            Method method = bean.getClass().getDeclaredMethod(methodName);
            method.setAccessible(true);
            method.invoke(bean);
        }
    }

    /** 取调用目标的方法名（"." 后、"(" 前） */
    public static String getMethodName(String invokeTarget) {
        String methodName = StringUtils.substringBefore(invokeTarget, "(");
        return StringUtils.substringAfterLast(methodName, ".");
    }

    /** 取 bean 名称或全限定类名 */
    public static String getBeanName(String invokeTarget) {
        String beanName = StringUtils.substringBefore(invokeTarget, "(");
        return StringUtils.substringBeforeLast(beanName, ".");
    }

    /** 解析方法参数（支持 '字符串'、true/false、L 后缀长整型、D 后缀双精度） */
    public static List<Object[]> getMethodParams(String invokeTarget) {
        String methodStr = StringUtils.substringBetween(invokeTarget, "(", ")");
        if (StringUtils.isBlank(methodStr)) {
            return null;
        }
        String[] methodParams = PARAM_SEPARATOR.split(methodStr);
        List<Object[]> classes = new LinkedList<>();
        for (String param : methodParams) {
            String temp = StringUtils.trimToEmpty(param);
            if (temp.startsWith("'") && temp.endsWith("'")) {
                classes.add(new Object[]{temp.substring(1, temp.length() - 1), String.class});
            } else if ("true".equalsIgnoreCase(temp) || "false".equalsIgnoreCase(temp)) {
                classes.add(new Object[]{Boolean.valueOf(temp), Boolean.class});
            } else if (temp.endsWith("L")) {
                classes.add(new Object[]{Long.valueOf(temp.substring(0, temp.length() - 1)), Long.class});
            } else if (temp.endsWith("D")) {
                classes.add(new Object[]{Double.valueOf(temp.substring(0, temp.length() - 1)), Double.class});
            } else {
                classes.add(new Object[]{Long.valueOf(temp), Long.class});
            }
        }
        return classes;
    }

    /** 是否全限定类名（超过一个 "."） */
    public static boolean isValidClassName(String invokeTarget) {
        return StringUtils.countMatches(invokeTarget, ".") > 1;
    }
}
