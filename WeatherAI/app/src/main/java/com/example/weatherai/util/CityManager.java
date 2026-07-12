package com.example.weatherai.util;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import java.util.ArrayList;
import java.util.List;

/**
 * 城市管理工具类
 * 使用SharedPreferences保存用户添加的城市列表
 */
public class CityManager {

    private static final String PREF_NAME = "city_list";
    private static final String KEY_CITIES = "cities";

    private final SharedPreferences sp;

    public CityManager(Context context) {
        sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    /**
     * 获取所有保存的城市名列表
     */
    public List<String> getCities() {
        List<String> cities = new ArrayList<>();
        String json = sp.getString(KEY_CITIES, "[]");
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                cities.add(arr.getString(i));
            }
        } catch (JSONException e) {
            e.printStackTrace();
        }
        return cities;
    }

    /**
     * 添加城市（不重复）
     */
    public void addCity(String city) {
        List<String> cities = getCities();
        if (!cities.contains(city)) {
            cities.add(0, city); // 新城市插到最前面
            saveCities(cities);
        }
    }

    /**
     * 删除城市
     */
    public void removeCity(String city) {
        List<String> cities = getCities();
        cities.remove(city);
        saveCities(cities);
    }

    /**
     * 获取默认显示的城市（第一个）
     */
    public String getDefaultCity() {
        List<String> cities = getCities();
        return cities.isEmpty() ? null : cities.get(0);
    }

    /**
     * 检查是否有已保存的城市
     */
    public boolean hasCities() {
        return !getCities().isEmpty();
    }

    private void saveCities(List<String> cities) {
        JSONArray arr = new JSONArray();
        for (String c : cities) {
            arr.put(c);
        }
        sp.edit().putString(KEY_CITIES, arr.toString()).apply();
    }
}
