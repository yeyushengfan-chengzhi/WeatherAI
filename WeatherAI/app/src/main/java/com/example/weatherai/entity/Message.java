package com.example.weatherai.entity;

/**
 * 聊天消息实体类
 */
public class Message {

    public static final int TYPE_USER = 1;     // 用户发送的消息
    public static final int TYPE_AI = 2;       // AI回复的消息

    private int type;          // 消息类型：TYPE_USER 或 TYPE_AI
    private String content;    // 消息内容
    private long timestamp;    // 发送时间戳

    public Message(int type, String content) {
        this.type = type;
        this.content = content;
        this.timestamp = System.currentTimeMillis();
    }

    public int getType() { return type; }
    public void setType(int type) { this.type = type; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
}
