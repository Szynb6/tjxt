package com.tianji.aigc.config;

import com.alibaba.cloud.nacos.NacosConfigManager;
import com.alibaba.nacos.api.config.listener.Listener;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicReference;

@Slf4j
@Getter
@Component
@RequiredArgsConstructor
public class PromptProperties {

    private static final String DATA_ID = "shared-prompt.txt";
    private static final String GROUP = "DEFAULT_GROUP";

    private final NacosConfigManager nacosConfigManager;
    private final AtomicReference<String> text = new AtomicReference<>();

    @PostConstruct
    public void init() {
        try {
            // 加载初始值（纯文本，直接就是提示语）
            String config = nacosConfigManager.getConfigService().getConfig(DATA_ID, GROUP, 5000);
            text.set(config);
            log.info("读取prompt成功");

            // 注册监听器，热更新
            nacosConfigManager.getConfigService().addListener(DATA_ID, GROUP, new Listener() {
                @Override
                public Executor getExecutor() {
                    return null;
                }

                @Override
                public void receiveConfigInfo(String configInfo) {
                    text.set(configInfo);  // 纯文本，拿到直接用，不需要解析
                    log.info("prompt已热更新");
                }
            });
        } catch (Exception e) {
            log.error("加载prompt失败", e);
        }
    }
}
