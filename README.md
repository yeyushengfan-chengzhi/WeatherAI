# WeatherAI 智能天气助手

> 一个基于 Android 原生开发的智能天气应用，集成和风天气 API 与通义千问 AI 大模型，提供实时天气查询与 AI 智能对话功能。

## 项目简介

WeatherAI 是一款 Android 天气应用，不仅能够展示实时天气信息（温度、湿度、风力、能见度等），还集成了通义千问大语言模型，用户可以就当前天气情况与 AI 进行自然语言对话，获取穿衣建议、出行推荐等智能化服务。

## 功能特性

### 天气查询
- 实时天气数据展示（温度、体感温度、天气状况、风力、湿度、能见度）
- 支持城市搜索与切换，城市列表本地持久化保存
- 天气数据 SQLite 本地缓存（1 小时有效期），打开即秒加载
- 天气图标用 Emoji 动态显示（晴 ☀️、多云 ⛅、雨 🌧️、雪 ❄️ 等）
- 网络失败时提供演示数据，方便模拟器调试

### AI 智能对话
- 集成通义千问大模型（OpenAI 兼容接口），支持流式输出（SSE）
- 打字机效果实时显示 AI 回复
- 自动携带当前天气数据作为上下文，AI 回答更精准
- 聊天记录 SQLite 持久化存储，支持清空历史
- 右上角菜单一键清空聊天记录

### 数据存储
- **SharedPreferences** — 保存用户城市列表
- **SQLite 数据库** — 存储聊天记录 + 天气缓存（两张表）

## 技术栈

| 类别 | 技术 |
|------|------|
| 开发语言 | Java |
| 最低 SDK | Android 5.0 (API 21) |
| 目标 SDK | Android 13 (API 33) |
| 构建工具 | Gradle 7.4 + AGP 7.3.1 |
| UI 组件 | Material Components + ConstraintLayout + RecyclerView |
| 网络请求 | OkHttp 4.10.0（支持 SSE 流式传输） |
| 数据解析 | org.json（原生 JSON 解析） |
| 数据存储 | SQLite（SQLiteOpenHelper）+ SharedPreferences |
| 天气数据 | [和风天气 API](https://dev.qweather.com/) |
| AI 对话 | [通义千问 API](https://dashscope.console.aliyun.com/)（OpenAI 兼容格式） |

## 项目结构

```
WeatherAI/
├── app/
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/example/weatherai/
│       │   ├── Config.java              # API 密钥与接口地址配置
│       │   ├── MainActivity.java         # 天气主界面
│       │   ├── ChatActivity.java         # AI 聊天界面
│       │   ├── adapter/
│       │   │   └── ChatAdapter.java      # 聊天消息列表适配器
│       │   ├── entity/
│       │   │   ├── Message.java          # 聊天消息实体类
│       │   │   └── WeatherInfo.java      # 天气信息实体类
│       │   └── util/
│       │       ├── HttpUtil.java          # OkHttp 网络请求工具（含 SSE 流式）
│       │       ├── ChatHistoryManager.java # SQLite 数据库管理器
│       │       └── CityManager.java       # 城市列表管理（SharedPreferences）
│       └── res/
│           ├── layout/                    # 界面布局文件
│           ├── drawable/                  # 图标与背景样式
│           ├── values/                    # 颜色、字符串、主题
│           └── menu/                      # 聊天页菜单
├── build.gradle                          # 模块级构建配置
├── settings.gradle                       # 仓库镜像配置（阿里云加速）
└── gradle/wrapper/                       # Gradle Wrapper
```

## 快速开始

### 环境要求

- Android Studio Dolphin 2021.3.1 或更高版本
- JDK 8
- Android SDK 33

### 配置步骤

1. **克隆项目**

   ```bash
   git clone https://github.com/你的用户名/WeatherAI.git
   cd WeatherAI
   ```

2. **用 Android Studio 打开项目**

   打开 Android Studio → File → Open → 选择 `WeatherAI/` 目录

3. **配置 API 密钥**

   打开 `app/src/main/java/com/example/weatherai/Config.java`，填入你自己的 API Key：

   ```java
   // 和风天气 API Key（免费注册：https://dev.qweather.com/）
   public static final String WEATHER_API_KEY = "你的和风天气Key";

   // 和风天气专属 Host（在控制台查看）
   private static final String HOST = "你的专属Host";

   // 通义千问 API Key（免费获取：https://dashscope.console.aliyun.com/）
   public static final String QWEN_API_KEY = "你的通义千问Key";
   ```

4. **运行项目**

   连接 Android 设备或模拟器，点击 Run 按钮。

## 核心实现说明

### 天气数据获取流程

```
用户输入城市名
    ↓
和风天气 Geo API（城市名 → Location ID）
    ↓
和风天气 Weather Now API（Location ID → 实时天气）
    ↓
解析 JSON → 更新 UI → 写入 SQLite 缓存
```

### AI 流式对话实现

使用 OkHttp 的 SSE（Server-Sent Events）模式，逐 token 接收 AI 回复：

```
用户发送问题
    ↓
构建请求（system prompt + 天气上下文 + 用户问题）
    ↓
POST 请求通义千问 API（stream=true）
    ↓
逐行读取 SSE 响应 → 提取 delta.content → 实时更新 UI（打字机效果）
    ↓
流结束 → 保存完整回复到 SQLite
```

### 本地缓存策略

| 数据 | 存储方式 | 有效期 |
|------|---------|--------|
| 城市列表 | SharedPreferences | 永久 |
| 聊天记录 | SQLite | 永久（手动清除） |
| 天气缓存 | SQLite | 1 小时 |

## 依赖库

```gradle
implementation 'androidx.appcompat:appcompat:1.4.1'
implementation 'com.google.android.material:material:1.5.0'
implementation 'androidx.constraintlayout:constraintlayout:2.1.3'
implementation 'androidx.recyclerview:recyclerview:1.2.1'
implementation 'com.squareup.okhttp3:okhttp:4.10.0'
implementation 'com.google.code.gson:gson:2.9.0'
```

## License

本项目仅供学习交流使用。
