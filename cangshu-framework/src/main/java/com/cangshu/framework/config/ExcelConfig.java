package com.cangshu.framework.config;

import com.cangshu.common.utils.ExcelDictHandler;
import com.cangshu.common.utils.ExcelUtil;
import com.cangshu.system.service.ISysDictTypeService;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;

/**
 * Excel 字典翻译装配：把字典服务接入通用模块的 Excel 工具。
 */
@Configuration
public class ExcelConfig {

    @Autowired
    private ISysDictTypeService dictTypeService;

    @PostConstruct
    public void init() {
        ExcelUtil.setDictHandler(new ExcelDictHandler() {
            @Override
            public String toLabel(String dictType, String dictValue) {
                return dictTypeService.selectDictLabel(dictType, dictValue);
            }

            @Override
            public String toValue(String dictType, String dictLabel) {
                return dictTypeService.selectDictValue(dictType, dictLabel);
            }
        });
    }
}