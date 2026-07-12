package com.example.weatherai.util;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.FormBody;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * 网络请求工具类
 * 封装OkHttp的GET和POST请求，支持回调
 */
public class HttpUtil {

    private static final String TAG = "HttpUtil";

    // 普通请求客户端（10秒超时）
    private static OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .build();

    // AI请求客户端（60秒超时，千问推理模型需要更长时间）
    private static OkHttpClient aiClient = new OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build();

    private static Handler mainHandler = new Handler(Looper.getMainLooper());

    /**
     * GET请求
     */
    public static void get(String url, final HttpCallback callback) {
        Log.d(TAG, "GET: " + url);
        Request request = new Request.Builder().url(url).build();
        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                mainHandler.post(() -> callback.onFailure(e.getMessage()));
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String body = response.body().string();
                if (response.isSuccessful()) {
                    mainHandler.post(() -> callback.onSuccess(body));
                } else {
                    mainHandler.post(() -> callback.onFailure("HTTP错误: " + response.code()));
                }
            }
        });
    }

    /**
     * POST请求（JSON格式）
     */
    public static void postJson(String url, String jsonBody, final HttpCallback callback) {
        Log.d(TAG, "POST: " + url);
        RequestBody body = RequestBody.create(
                jsonBody, MediaType.parse("application/json; charset=utf-8"));
        Request request = new Request.Builder()
                .url(url)
                .post(body)
                .build();
        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                mainHandler.post(() -> callback.onFailure(e.getMessage()));
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String responseBody = response.body().string();
                if (response.isSuccessful()) {
                    mainHandler.post(() -> callback.onSuccess(responseBody));
                } else {
                    mainHandler.post(() -> callback.onFailure("HTTP错误: " + response.code()));
                }
            }
        });
    }

    /**
     * POST请求（带Bearer Token认证，用于调用千问等AI接口）
     * 使用 aiClient，超时时间更长（60秒）
     */
    public static void postJsonWithAuth(String url, String jsonBody, String apiKey,
                                         final HttpCallback callback) {
        Log.d(TAG, "POST Auth: " + url);
        RequestBody body = RequestBody.create(
                jsonBody, MediaType.parse("application/json; charset=utf-8"));
        Request request = new Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer " + apiKey)
                .post(body)
                .build();
        aiClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                String err = "网络错误: " + e.getMessage();
                Log.e(TAG, err, e);
                mainHandler.post(() -> callback.onFailure(err));
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String responseBody = response.body().string();
                Log.d(TAG, "AI响应码: " + response.code());
                if (response.isSuccessful()) {
                    mainHandler.post(() -> callback.onSuccess(responseBody));
                } else {
                    String err = "HTTP错误: " + response.code() + "，响应: " + responseBody;
                    Log.e(TAG, err);
                    mainHandler.post(() -> callback.onFailure(err));
                }
            }
        });
    }

    /**
     * 网络回调接口
     */
    public interface HttpCallback {
        void onSuccess(String response);
        void onFailure(String errorMsg);
    }

    // ========== 流式输出（SSE） ==========
    /**
     * 流式POST请求（SSE Server-Sent Events）
     * 适用于通义千问等支持流式输出的AI接口
     *
     * 工作原理：
     * 1. 发送 stream=true 的请求
     * 2. 服务器逐个返回 token（data: {...}\n）
     * 3. 每收到一个 token 就回调 onStreamToken
     * 4. 收到 [DONE] 时回调 onStreamComplete
     */
    public static void postJsonWithAuthStream(String url, String jsonBody, String apiKey,
                                              final StreamCallback callback) {
        Log.d(TAG, "POST Auth Stream: " + url);
        RequestBody body = RequestBody.create(
                jsonBody, MediaType.parse("application/json; charset=utf-8"));
        Request request = new Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer " + apiKey)
                .addHeader("Accept", "text/event-stream")   // 告诉服务器我们要流式响应
                .post(body)
                .build();
        aiClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                String err = "流式请求失败: " + e.getMessage();
                Log.e(TAG, err, e);
                mainHandler.post(() -> callback.onStreamError(err));
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (!response.isSuccessful()) {
                    String err = "HTTP错误: " + response.code() + "\n" +
                            response.body().string();
                    Log.e(TAG, err);
                    mainHandler.post(() -> callback.onStreamError(err));
                    return;
                }

                // 流式读取SSE响应
                mainHandler.post(() -> callback.onStreamStart());

                InputStream is = response.body().byteStream();
                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(is, "UTF-8"));
                String line;

                try {
                    while ((line = reader.readLine()) != null) {
                        if (line.isEmpty()) continue;  // SSE空行跳过

                        if (line.startsWith("data: ")) {
                            String data = line.substring(6).trim();

                            // [DONE] 表示流结束
                            if ("[DONE]".equals(data)) {
                                mainHandler.post(() -> callback.onStreamComplete());
                                return;
                            }

                            // 解析JSON，提取delta content
                            final String token = extractToken(data);
                            if (token != null && !token.isEmpty()) {
                                mainHandler.post(() -> callback.onStreamToken(token));
                            }
                        }
                    }
                    // 正常读完
                    mainHandler.post(() -> callback.onStreamComplete());
                } catch (Exception e) {
                    String err = "流式读取异常: " + e.getMessage();
                    Log.e(TAG, err, e);
                    mainHandler.post(() -> callback.onStreamError(err));
                } finally {
                    try { is.close(); } catch (Exception ignored) {}
                    try { reader.close(); } catch (Exception ignored) {}
                }
            }
        });
    }

    /**
     * 从SSE的data JSON中提取token内容
     */
    private static String extractToken(String jsonData) {
        try {
            JSONObject obj = new JSONObject(jsonData);
            JSONArray choices = obj.getJSONArray("choices");
            if (choices.length() > 0) {
                JSONObject delta = choices.getJSONObject(0)
                        .optJSONObject("delta");
                if (delta != null) {
                    return delta.optString("content", "");
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "解析SSE token失败: " + e.getMessage());
        }
        return null;
    }

    /**
     * 流式输出回调接口
     */
    public interface StreamCallback {
        /** 流开始（显示"思考中..."） */
        void onStreamStart();
        /** 收到一段文本，追加到当前消息 */
        void onStreamToken(String token);
        /** 流正常结束 */
        void onStreamComplete();
        /** 出错 */
        void onStreamError(String errorMsg);
    }
}
