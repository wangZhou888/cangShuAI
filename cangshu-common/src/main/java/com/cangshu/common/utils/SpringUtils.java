package com.cangshu.common.utils;

import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Spring 上下文持有者：供非托管类（Quartz Job、异步工厂等）获取 Bean。
 */
@Component
@SuppressWarnings("unchecked")
public class SpringUtils implements BeanFactoryPostProcessor, ApplicationContextAware {

    private static ConfigurableListableBeanFactory beanFactory;
    private static ApplicationContext applicationContext;

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException {
        SpringUtils.beanFactory = beanFactory;
    }

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        SpringUtils.applicationContext = applicationContext;
    }

    public static <T> T getBean(String name) {
        return (T) beanFactory.getBean(name);
    }

    public static <T> T getBean(Class<T> clazz) {
        return beanFactory.getBean(clazz);
    }

    public static boolean containsBean(String name) {
        return beanFactory.containsBean(name);
    }

    public static String getProperty(String key) {
        Environment env = applicationContext.getEnvironment();
        return env.getProperty(key);
    }

    public static String getProperty(String key, String defaultValue) {
        Environment env = applicationContext.getEnvironment();
        return env.getProperty(key, defaultValue);
    }
}