package com.example.weatherai.util;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.example.weatherai.entity.Message;

import java.util.ArrayList;
import java.util.List;

/**
 * SQLite 数据库管理器
 *
 * 两张表：
 * 1. chat_history   - 聊天历史记录
 * 2. weather_cache  - 天气数据缓存（1小时有效）
 */
public class ChatHistoryManager {

    private static final String DB_NAME = "weather_ai.db";
    private static final int DB_VERSION = 1;

    // ===== 聊天记录表 =====
    private static final String TABLE_CHAT = "chat_history";
    private static final String COL_CHAT_ID = "_id";
    private static final String COL_CHAT_TYPE = "type";       // 1=用户, 2=AI
    private static final String COL_CHAT_CONTENT = "content";
    private static final String COL_CHAT_TIME = "timestamp";

    // ===== 天气缓存表 =====
    private static final String TABLE_CACHE = "weather_cache";
    private static final String COL_CACHE_ID = "_id";
    private static final String COL_CACHE_CITY = "city";
    private static final String COL_CACHE_DATA = "json_data";   // WeatherInfo的JSON字符串
    private static final String COL_CACHE_TIME = "timestamp";

    // 缓存有效期：1小时（毫秒）
    public static final long CACHE_TTL_MS = 60 * 60 * 1000;

    private DBHelper dbHelper;

    public ChatHistoryManager(Context context) {
        dbHelper = new DBHelper(context);
    }

    // ==================== 聊天记录 CRUD ====================

    /**
     * 保存一条聊天消息
     */
    public void saveMessage(Message msg) {
        SQLiteDatabase db = null;
        try {
            db = dbHelper.getWritableDatabase();
            ContentValues values = new ContentValues();
            values.put(COL_CHAT_TYPE, msg.getType());
            values.put(COL_CHAT_CONTENT, msg.getContent());
            values.put(COL_CHAT_TIME, msg.getTimestamp());
            db.insert(TABLE_CHAT, null, values);
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (db != null) db.close();
        }
    }

    /**
     * 查询所有聊天记录（按时间正序）
     */
    public List<Message> getAllMessages() {
        List<Message> list = new ArrayList<>();
        SQLiteDatabase db = null;
        Cursor cursor = null;
        try {
            db = dbHelper.getReadableDatabase();
            cursor = db.query(
                    TABLE_CHAT,
                    new String[]{COL_CHAT_TYPE, COL_CHAT_CONTENT, COL_CHAT_TIME},
                    null, null, null, null,
                    COL_CHAT_TIME + " ASC"
            );
            while (cursor.moveToNext()) {
                int type = cursor.getInt(cursor.getColumnIndexOrThrow(COL_CHAT_TYPE));
                String content = cursor.getString(cursor.getColumnIndexOrThrow(COL_CHAT_CONTENT));
                long timestamp = cursor.getLong(cursor.getColumnIndexOrThrow(COL_CHAT_TIME));

                Message msg = new Message(type, content);
                msg.setTimestamp(timestamp);
                list.add(msg);
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (cursor != null) cursor.close();
            if (db != null) db.close();
        }
        return list;
    }

    /**
     * 删除所有聊天记录
     */
    public void clearAllMessages() {
        SQLiteDatabase db = null;
        try {
            db = dbHelper.getWritableDatabase();
            db.delete(TABLE_CHAT, null, null);
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (db != null) db.close();
        }
    }

    /**
     * 获取聊天记录条数
     */
    public int getMessageCount() {
        SQLiteDatabase db = null;
        Cursor cursor = null;
        try {
            db = dbHelper.getReadableDatabase();
            cursor = db.rawQuery("SELECT COUNT(*) FROM " + TABLE_CHAT, null);
            if (cursor.moveToFirst()) {
                return cursor.getInt(0);
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (cursor != null) cursor.close();
            if (db != null) db.close();
        }
        return 0;
    }

    // ==================== 天气缓存 CRUD ====================

    /**
     * 保存天气缓存
     *
     * @param city 城市名
     * @param jsonData WeatherInfo.toCacheJson() 返回的JSON字符串
     */
    public void saveWeatherCache(String city, String jsonData) {
        SQLiteDatabase db = null;
        try {
            db = dbHelper.getWritableDatabase();

            // 先删除该城市的旧缓存（upsert模式）
            db.delete(TABLE_CACHE, COL_CACHE_CITY + "=?", new String[]{city});

            ContentValues values = new ContentValues();
            values.put(COL_CACHE_CITY, city);
            values.put(COL_CACHE_DATA, jsonData);
            values.put(COL_CACHE_TIME, System.currentTimeMillis());
            db.insert(TABLE_CACHE, null, values);
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (db != null) db.close();
        }
    }

    /**
     * 查询天气缓存
     *
     * @return 缓存的JSON字符串，null表示无有效缓存
     */
    public String getWeatherCache(String city) {
        SQLiteDatabase db = null;
        Cursor cursor = null;
        try {
            db = dbHelper.getReadableDatabase();
            cursor = db.query(
                    TABLE_CACHE,
                    new String[]{COL_CACHE_DATA, COL_CACHE_TIME},
                    COL_CACHE_CITY + "=?",
                    new String[]{city},
                    null, null, null
            );
            if (cursor.moveToFirst()) {
                long cachedTime = cursor.getLong(cursor.getColumnIndexOrThrow(COL_CACHE_TIME));
                // 检查是否过期（超过1小时）
                if (System.currentTimeMillis() - cachedTime < CACHE_TTL_MS) {
                    return cursor.getString(cursor.getColumnIndexOrThrow(COL_CACHE_DATA));
                }
                // 过期了，删掉旧缓存
                cursor.close();
                db.delete(TABLE_CACHE, COL_CACHE_CITY + "=?", new String[]{city});
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (cursor != null) cursor.close();
            if (db != null) db.close();
        }
        return null;
    }

    /**
     * 清除所有天气缓存
     */
    public void clearWeatherCache() {
        SQLiteDatabase db = null;
        try {
            db = dbHelper.getWritableDatabase();
            db.delete(TABLE_CACHE, null, null);
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (db != null) db.close();
        }
    }

    // ==================== 内部类：SQLiteOpenHelper ====================

    private static class DBHelper extends SQLiteOpenHelper {

        DBHelper(Context context) {
            super(context, DB_NAME, null, DB_VERSION);
        }

        @Override
        public void onCreate(SQLiteDatabase db) {
            // 创建聊天记录表
            db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_CHAT + " ("
                    + COL_CHAT_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + COL_CHAT_TYPE + " INTEGER NOT NULL, "
                    + COL_CHAT_CONTENT + " TEXT NOT NULL, "
                    + COL_CHAT_TIME + " INTEGER NOT NULL"
                    + ")");

            // 创建天气缓存表
            db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_CACHE + " ("
                    + COL_CACHE_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + COL_CACHE_CITY + " TEXT UNIQUE NOT NULL, "
                    + COL_CACHE_DATA + " TEXT, "
                    + COL_CACHE_TIME + " INTEGER NOT NULL"
                    + ")");
        }

        @Override
        public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
            // 升级策略：删掉重建（课程项目够用）
            db.execSQL("DROP TABLE IF EXISTS " + TABLE_CHAT);
            db.execSQL("DROP TABLE IF EXISTS " + TABLE_CACHE);
            onCreate(db);
        }
    }
}
