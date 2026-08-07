package com.tianji.aigc;

import com.alibaba.cloud.nacos.NacosConfigManager;
import com.alibaba.nacos.api.exception.NacosException;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
public class TestAI {
    @Resource
    private NacosConfigManager nacosConfigManager;

    @Test
    public void t1() throws NacosException {
        String DATA_ID = "shared-prompt.yaml";
        String GROUP = "DEFAULT_GROUP";
        String config = nacosConfigManager.getConfigService().getConfig(DATA_ID, GROUP, 2000L);
        System.out.println(config);
    }
}
