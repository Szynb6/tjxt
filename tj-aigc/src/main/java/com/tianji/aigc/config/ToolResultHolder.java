package com.tianji.aigc.config;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 工具结果保持器，存储Tool执行结果，请求结束后通过SSE发给前端
 *
 * @author zzj
 * @version 1.0
 */
public class ToolResultHolder {

    // { requestId → { fieldName → 数据对象 } }
    private static final Map<String, Map<String, Object>> HANDLER_MAP = new ConcurrentHashMap<>();

    private ToolResultHolder() {}

    /**
     * 存储Tool执行结果
     *
     * @param key    请求ID
     * @param field  数据字段名（如 courseInfo_1542345）
     * @param result Tool返回的数据对象
     */
    public static void put(String key, String field, Object result) {
        if (key == null || field == null) {
            return;
        }
        Map<String, Object> fields = HANDLER_MAP.get(key);
        if (fields == null) {
            fields = new ConcurrentHashMap<>();
            HANDLER_MAP.put(key, fields);
        }
        fields.put(field, result);
    }

    /**
     * 获取本次请求的所有Tool结果
     */
    public static Map<String, Object> get(String key) {
        if (key == null) {
            return null;
        }
        return HANDLER_MAP.get(key);
    }

    /**
     * 获取本次请求中某个Tool的结果
     */
    public static Object get(String key, String field) {
        if (key == null || field == null) {
            return null;
        }
        Map<String, Object> fields = HANDLER_MAP.get(key);
        if (fields == null) {
            return null;
        }
        return fields.get(field);
    }

    /**
     * 请求处理完毕，清除数据，防止内存泄漏
     */
    public static void remove(String key) {
        if (key != null) {
            HANDLER_MAP.remove(key);
        }
    }
}
