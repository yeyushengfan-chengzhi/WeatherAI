package com.example.weatherai;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.weatherai.adapter.ChatAdapter;
import com.example.weatherai.entity.Message;
import com.example.weatherai.util.ChatHistoryManager;
import com.example.weatherai.util.HttpUtil;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * AI聊天界面
 *
 * 功能：
 * 1. 接收从MainActivity传来的天气数据
 * 2. 用户输入问题后，将天气数据+问题一起发给通义千问API
 * 3. 展示AI的智能回复
 */
public class ChatActivity extends AppCompatActivity {

    private RecyclerView rvChat;
    private EditText etInput;
    private TextView btnSend;
    private ImageView btnBack;

    private ChatAdapter chatAdapter;
    private List<Message> messageList;
    private String weatherSummary;  // 从MainActivity传入的天气摘要
    private ChatHistoryManager dbManager;  // 数据库管理器
    private Message lastUserMessage;  // 最近发送的用户消息（用于AI回复后一起保存）

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);

        // 接收天气数据
        weatherSummary = getIntent().getStringExtra("weather_info");

        // 初始化数据库
        dbManager = new ChatHistoryManager(this);

        initViews();
        initChat();
    }

    /**
     * 初始化控件
     */
    private void initViews() {
        rvChat = findViewById(R.id.rv_chat);
        etInput = findViewById(R.id.et_input);
        btnSend = findViewById(R.id.btn_send);
        btnBack = findViewById(R.id.btn_back);

        // 返回按钮
        btnBack.setOnClickListener(v -> finish());

        // 发送按钮点击
        btnSend.setOnClickListener(v -> sendMessage());

        // 输入框回车发送
        etInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND ||
                    (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                            && event.getAction() == KeyEvent.ACTION_UP)) {
                sendMessage();
                return true;
            }
            return false;
        });
    }

    /**
     * 初始化聊天列表
     * 优先加载数据库中的历史记录，如果没有则显示欢迎消息
     */
    private void initChat() {
        messageList = new ArrayList<>();

        // 尝试从数据库加载历史记录
        List<Message> history = dbManager.getAllMessages();
        if (history != null && !history.isEmpty()) {
            // 有历史记录，直接加载（不重复显示欢迎消息）
            messageList.addAll(history);
        } else {
            // 没有历史记录，AI主动发一条欢迎消息
            String welcomeMsg;
            if (!TextUtils.isEmpty(weatherSummary)) {
                welcomeMsg = "你好！我是智能天气助手。\n\n" + weatherSummary +
                        "\n你可以问我关于穿衣、出行、运动等方面的问题。";
            } else {
                welcomeMsg = "你好！我是智能天气助手。\n\n暂时没有收到天气数据，请返回天气页面重新进入。";
            }
            Message welcome = new Message(Message.TYPE_AI, welcomeMsg);
            messageList.add(welcome);
            // 欢迎消息也保存到数据库
            dbManager.saveMessage(welcome);
        }

        chatAdapter = new ChatAdapter(messageList);
        rvChat.setLayoutManager(new LinearLayoutManager(this));
        rvChat.setAdapter(chatAdapter);

        // 自动滚动到最后
        scrollToBottom();
    }

    /**
     * 发送消息
     */
    private void sendMessage() {
        String input = etInput.getText().toString().trim();
        if (TextUtils.isEmpty(input)) return;

        // 清空输入框
        etInput.setText("");

        // 显示用户消息
        Message userMsg = new Message(Message.TYPE_USER, input);
        chatAdapter.addMessage(userMsg);

        // 保存用户消息到数据库
        dbManager.saveMessage(userMsg);
        // 记录最近用户消息（AI回复完成后一起标记完成）
        lastUserMessage = userMsg;

        scrollToBottom();

        // 调用千问AI接口
        callQwenApi(input);
    }

    /**
     * 调用通义千问API
     */
    private void callQwenApi(String userQuestion) {
        String apiKey = Config.QWEN_API_KEY;
        if (TextUtils.isEmpty(apiKey)) {
            // API Key为空时给出提示
            chatAdapter.addMessage(new Message(Message.TYPE_AI,
                    "⚠️ 请先在 Config.java 中填写通义千问API Key，\n" +
                    "然后在 dashscope.console.aliyun.com 获取免费Key。"));
            scrollToBottom();
            return;
        }

        // 构建请求体（OpenAI兼容格式，适用于 qwen3.7-plus 等新模型）
        try {
            JSONObject requestBody = new JSONObject();
            requestBody.put("model", Config.QWEN_MODEL);

            // 构建 messages 数组（OpenAI标准格式）
            JSONArray messages = new JSONArray();

            // system 消息：定义AI角色
            JSONObject systemMsg = new JSONObject();
            systemMsg.put("role", "system");
            systemMsg.put("content", Config.QWEN_SYSTEM_PROMPT);
            messages.put(systemMsg);

            // user 消息：带上天气数据+用户问题
            JSONObject userMsgJson = new JSONObject();
            userMsgJson.put("role", "user");
            if (!TextUtils.isEmpty(weatherSummary)) {
                userMsgJson.put("content",
                        "当前天气情况：\n" + weatherSummary + "\n\n" + userQuestion);
            } else {
                userMsgJson.put("content", userQuestion);
            }
            messages.put(userMsgJson);

            requestBody.put("messages", messages);
            requestBody.put("temperature", 0.7);

            // 开启流式输出（token逐个返回）
            requestBody.put("stream", true);

            // 发起流式POST请求（带API Key认证）
            HttpUtil.postJsonWithAuthStream(Config.QWEN_URL, requestBody.toString(), apiKey,
                    new HttpUtil.StreamCallback() {
                        private Message aiMessage;  // 当前正在构建的AI消息
                        private StringBuilder fullReply = new StringBuilder();

                        @Override
                        public void onStreamStart() {
                            // 显示"思考中..."消息
                            aiMessage = new Message(Message.TYPE_AI, "🤔 AI正在思考...");
                            chatAdapter.addMessage(aiMessage);
                            fullReply.setLength(0);
                            scrollToBottom();
                        }

                        @Override
                        public void onStreamToken(String token) {
                            fullReply.append(token);
                            // 实时更新消息内容（打字机效果）
                            aiMessage.setContent(fullReply.toString());
                            chatAdapter.notifyItemChanged(
                                    messageList.size() - 1);
                            scrollToBottom();
                        }

                        @Override
                        public void onStreamComplete() {
                            Log.d("ChatActivity", "流式输出完成，总长度: " + fullReply.length());
                            // AI回复完成后保存到数据库
                            if (aiMessage != null && fullReply.length() > 0) {
                                dbManager.saveMessage(aiMessage);
                                // 清除用户消息引用
                                lastUserMessage = null;
                            }
                            scrollToBottom();
                        }

                        @Override
                        public void onStreamError(String errorMsg) {
                            String displayErr = "⚠️ 流式请求失败\n" + errorMsg;
                            if (fullReply.length() > 0) {
                                // 已经有部分内容，显示已有内容+错误提示
                                fullReply.append("\n\n[连接中断]");
                                if (aiMessage != null) {
                                    aiMessage.setContent(fullReply.toString());
                                    chatAdapter.notifyItemChanged(
                                            messageList.size() - 1);
                                    // 部分回复也保存到数据库
                                    dbManager.saveMessage(aiMessage);
                                }
                            } else {
                                // 一开始就失败了，添加错误消息（不保存错误消息到DB）
                                chatAdapter.addMessage(new Message(
                                        Message.TYPE_AI, displayErr));
                            }
                            lastUserMessage = null;
                            scrollToBottom();
                            runOnUiThread(() ->
                                Toast.makeText(ChatActivity.this,
                                    "AI请求失败", Toast.LENGTH_SHORT).show()
                            );
                        }
                    });

        } catch (Exception e) {
            e.printStackTrace();
            chatAdapter.addMessage(new Message(Message.TYPE_AI,
                    "构建请求失败: " + e.getMessage()));
            scrollToBottom();
        }
    }

    /**
     * 解析千问API的响应（兼容 qwen3.7 推理模型）
     */
    private void parseQwenResponse(String json) {
        try {
            JSONObject obj = new JSONObject(json);

            // 检查错误信息（OpenAI兼容格式）
            if (obj.has("error")) {
                String errMsg = obj.getJSONObject("error").optString("message", json);
                chatAdapter.addMessage(new Message(Message.TYPE_AI,
                        "⚠️ AI返回错误:\n" + errMsg));
                scrollToBottom();
                return;
            }

            // 解析AI回复内容（OpenAI兼容格式）
            JSONArray choices = obj.getJSONArray("choices");
            JSONObject message = choices.getJSONObject(0).getJSONObject("message");

            // qwen3.7 可能把回答放在 reasoning_content，content 为空
            String aiReply = message.optString("content", "");
            if (TextUtils.isEmpty(aiReply)) {
                String reasoning = message.optString("reasoning_content", "");
                if (!TextUtils.isEmpty(reasoning)) {
                    // 取推理内容的最后一段作为回答
                    aiReply = "（模型推理中...）\n" + reasoning.substring(Math.max(0, reasoning.length() - 200));
                }
            }
            if (TextUtils.isEmpty(aiReply)) {
                aiReply = "（AI返回内容为空，请重试）";
            }

            chatAdapter.addMessage(new Message(Message.TYPE_AI, aiReply));
            scrollToBottom();

        } catch (Exception e) {
            e.printStackTrace();
            chatAdapter.addMessage(new Message(Message.TYPE_AI,
                    "⚠️ 解析AI回复失败:\n" + e.getMessage() + "\n\n原始响应:\n" + json.substring(0, Math.min(200, json.length()))));
            scrollToBottom();
        }
    }

    /**
     * 创建右上角菜单（清空聊天记录）
     */
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_chat, menu);
        return true;
    }

    /**
     * 处理菜单点击
     */
    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.action_clear_history) {
            // 弹出确认对话框
            new AlertDialog.Builder(this)
                    .setTitle("清空聊天记录")
                    .setMessage("确定要清空所有聊天记录吗？")
                    .setPositiveButton("确定", (dialog, which) -> {
                        // 清空数据库
                        dbManager.clearAllMessages();
                        // 清空内存列表
                        messageList.clear();
                        chatAdapter.notifyDataSetChanged();
                        // 重新显示欢迎消息
                        String welcomeMsg;
                        if (!TextUtils.isEmpty(weatherSummary)) {
                            welcomeMsg = "你好！我是智能天气助手。\n\n" + weatherSummary +
                                    "\n你可以问我关于穿衣、出行、运动等方面的问题。";
                        } else {
                            welcomeMsg = "你好！我是智能天气助手。\n\n暂时没有收到天气数据，请返回天气页面重新进入。";
                        }
                        Message welcome = new Message(Message.TYPE_AI, welcomeMsg);
                        messageList.add(welcome);
                        dbManager.saveMessage(welcome);
                        chatAdapter.notifyItemInserted(messageList.size() - 1);
                        scrollToBottom();
                        Toast.makeText(this, "聊天记录已清空", Toast.LENGTH_SHORT).show();
                    })
                    .setNegativeButton("取消", null)
                    .show();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    /**
     * 滚动聊天列表到底部
     */
    private void scrollToBottom() {
        rvChat.post(() -> {
            int count = chatAdapter.getItemCount();
            if (count > 0) {
                rvChat.smoothScrollToPosition(count - 1);
            }
        });
    }
}
