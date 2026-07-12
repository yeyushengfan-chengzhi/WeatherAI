package com.example.weatherai;

/**
 * 配置类 - API密钥和地址
 * ============================
 * 使用前必须填写以下内容：
 *
 * 1. 和风天气API Key：
 *    访问 https://dev.qweather.com/ 免费注册，创建应用后获取Key
 *
 * 2. 通义千问 API Key：
 *    访问 https://dashscope.console.aliyun.com/ 获取API Key
 */

public class Config {

    // ========== 和风天气配置 ==========
    // ⚠️ 请填入你的和风天气API Key（免费注册：dev.qweather.com）
    public static final String WEATHER_API_KEY = "YOUR_QWEATHER_API_KEY";

    // 专属API Host（在控制台 https://console.qweather.com/setting 查看）
    private static final String HOST = "YOUR_QWEATHER_HOST";

    // 实时天气接口（免费订阅可用）
    public static final String WEATHER_NOW_URL = "https://" + HOST + "/v7/weather/now";

    // 3天天气预报接口
    public static final String WEATHER_3D_URL = "https://" + HOST + "/v7/weather/3d";

    // 城市搜索接口（输入城市名获取Location ID）
    public static final String GEO_LOOKUP_URL = "https://" + HOST + "/geo/v2/city/lookup";


    public static final String QWEN_MODEL = "qwen3.7-plus";

    // ⚠️ 请填入你的通义千问API Key（dashscope.console.aliyun.com）
    public static final String QWEN_API_KEY = "YOUR_DASHSCOPE_API_KEY";

    // 千问API地址（OpenAI兼容格式，支持 qwen3.7-plus 等新模型）
    // ⚠️ 不要改动这个地址，这是官方标准地址
    public static final String QWEN_URL =
        "https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions";

    // AI系统提示词（定义AI角色和行为）
    public static final String QWEN_SYSTEM_PROMPT =
        "你是一个友好的智能天气助手。你会收到当前城市的实时天气数据，" +
        "包括温度、天气状况、湿度、风力等信息。" +
        "请根据这些信息为用户提供穿衣建议、出行建议、运动建议等实用信息。" +
        "回答要简洁友好，不超过3句话，语气自然。";
}
