package com.example.weatherai;

import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import com.example.weatherai.entity.WeatherInfo;
import com.example.weatherai.util.ChatHistoryManager;
import com.example.weatherai.util.CityManager;
import com.example.weatherai.util.HttpUtil;

import org.json.JSONObject;

/**
 * 主界面 - 天气预报展示
 *
 * 功能：
 * 1. 显示当前城市天气（温度、湿度、风力、能见度等）
 * 2. 右下角FAB按钮跳转到AI聊天界面
 * 3. 支持添加/切换城市（保存到SharedPreferences）
 * 4. 默认显示"北京"，用户可自行修改
 */
public class MainActivity extends AppCompatActivity {

    private FloatingActionButton fabAskAi;
    private TextView tvCityName, tvTemp, tvWeatherText, tvFeelsLike;
    private TextView tvWind, tvHumidity, tvVisibility, tvAddCity;

    private CityManager cityManager;
    private ChatHistoryManager dbManager;  // 数据库管理器（天气缓存）
    private WeatherInfo currentWeather;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // 状态栏颜色设置
        getWindow().setStatusBarColor(ContextCompat.getColor(this, R.color.colorPrimaryDark));

        initViews();
        cityManager = new CityManager(this);
        dbManager = new ChatHistoryManager(this);  // 初始化数据库

        // FAB按钮：跳转AI聊天
        fabAskAi.setOnClickListener(v -> {
            if (currentWeather == null) {
                Toast.makeText(this, "天气数据还在加载中...", Toast.LENGTH_SHORT).show();
                return;
            }
            Intent intent = new Intent(MainActivity.this, ChatActivity.class);
            intent.putExtra("weather_info", currentWeather.toAiSummary());
            startActivity(intent);
        });

        // 添加/切换城市
        tvAddCity.setOnClickListener(v -> showAddCityDialog());

        // 加载默认城市天气
        loadWeather();
    }

    /**
     * 初始化控件
     */
    private void initViews() {
        tvCityName = findViewById(R.id.tv_city_name);
        tvTemp = findViewById(R.id.tv_temp);
        tvWeatherText = findViewById(R.id.tv_weather_text);
        tvFeelsLike = findViewById(R.id.tv_feels_like);
        tvWind = findViewById(R.id.tv_wind);
        tvHumidity = findViewById(R.id.tv_humidity);
        tvVisibility = findViewById(R.id.tv_visibility);

        fabAskAi = findViewById(R.id.fab_ask_ai);
        tvAddCity = findViewById(R.id.tv_add_city);
    }

    /**
     * 加载默认城市的天气（优先使用本地缓存）
     */
    private void loadWeather() {
        String defaultCity = cityManager.getDefaultCity();
        if (defaultCity == null) {
            // 首次使用，默认北京并保存
            defaultCity = "北京";
            cityManager.addCity(defaultCity);
        }

        // 先查数据库缓存
        String cachedJson = dbManager.getWeatherCache(defaultCity);
        if (cachedJson != null && !cachedJson.isEmpty()) {
            // 缓存命中，直接用缓存数据显示（秒开！）
            Log.d("MainActivity", "天气缓存命中: " + defaultCity);
            currentWeather = WeatherInfo.fromCacheJson(cachedJson);
            if (currentWeather != null) {
                updateUI(currentWeather);
                Toast.makeText(this, "已加载缓存数据 ⚡", Toast.LENGTH_SHORT).show();
                return;
            }
        }

        // 无缓存或缓存过期，请求网络
        requestWeather(defaultCity);
    }

    /**
     * 弹出添加城市对话框
     */
    private void showAddCityDialog() {
        EditText editText = new EditText(this);
        editText.setHint("输入城市名称，如：上海");
        editText.setSingleLine(true);

        new AlertDialog.Builder(this)
                .setTitle("切换城市")
                .setMessage("输入要查询的城市名")
                .setView(editText)
                .setPositiveButton("确定", (dialog, which) -> {
                    String city = editText.getText().toString().trim();
                    if (!TextUtils.isEmpty(city)) {
                        // 保存城市
                        cityManager.addCity(city);
                        // 查询该城市天气
                        requestWeather(city);
                    } else {
                        Toast.makeText(MainActivity.this, "城市名不能为空", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    /**
     * 第一步：根据城市名称获取Location ID
     * 和风天气需要先用城市名查到Location ID，再用ID查天气
     */
    private void requestWeather(String cityName) {
        tvCityName.setText(cityName);
        tvTemp.setText("...");
        tvWeatherText.setText("正在查询...");

        String apiKey = Config.WEATHER_API_KEY;
        if (TextUtils.isEmpty(apiKey)) {
            showError("请在Config.java中填写和风天气API Key");
            return;
        }

        String url = Config.GEO_LOOKUP_URL + "?location=" + cityName + "&key=" + apiKey;

        HttpUtil.get(url, new HttpUtil.HttpCallback() {
            @Override
            public void onSuccess(String response) {
                parseLocationId(response, cityName);
            }

            @Override
            public void onFailure(String errorMsg) {
                showError("城市查找失败: " + errorMsg);
            }
        });
    }

    /**
     * 解析Location ID，然后请求实时天气
     */
    private void parseLocationId(String json, String cityName) {
        try {
            JSONObject obj = new JSONObject(json);
            int code = obj.getInt("code");
            if (code != 200) {
                showError("未找到城市: " + cityName);
                return;
            }

            String locationId = obj.getJSONArray("location")
                    .getJSONObject(0)
                    .getString("id");

            // 用Location ID请求实时天气
            String url = Config.WEATHER_NOW_URL
                    + "?location=" + locationId
                    + "&key=" + Config.WEATHER_API_KEY;

            HttpUtil.get(url, new HttpUtil.HttpCallback() {
                @Override
                public void onSuccess(String response) {
                    parseWeather(response, cityName, locationId);
                }

                @Override
                public void onFailure(String errorMsg) {
                    showError("天气查询失败: " + errorMsg);
                }
            });

        } catch (Exception e) {
            e.printStackTrace();
            showError("解析城市数据失败");
        }
    }

    /**
     * 解析天气数据并更新UI
     */
    private void parseWeather(String json, String cityName, String locationId) {
        try {
            JSONObject obj = new JSONObject(json);
            int code = obj.getInt("code");
            if (code != 200) {
                showError("天气数据异常: " + obj.optString("referenceTime", "未知错误"));
                return;
            }

            JSONObject now = obj.getJSONObject("now");

            currentWeather = new WeatherInfo();
            currentWeather.setCity(cityName);
            currentWeather.setLocationId(locationId);
            currentWeather.setTemp(now.getString("temp"));
            currentWeather.setFeelsLike(now.getString("feelsLike"));
            currentWeather.setText(now.getString("text"));
            currentWeather.setWindDir(now.getString("windDir"));
            currentWeather.setWindScale(now.getString("windScale"));
            currentWeather.setHumidity(now.getString("humidity"));
            currentWeather.setPressure(now.optString("pressure", ""));
            currentWeather.setVis(now.getString("vis"));
            currentWeather.setUpdateTime(now.optString("obsTime", ""));

            // 保存到本地缓存（下次打开秒加载）
            dbManager.saveWeatherCache(cityName, currentWeather.toCacheJson());

            // 更新UI
            runOnUiThread(() -> updateUI(currentWeather));

        } catch (Exception e) {
            e.printStackTrace();
            showError("解析天气数据失败");
        }
    }

    /**
     * 更新界面显示
     */
    private void updateUI(WeatherInfo info) {
        tvCityName.setText(info.getCity());
        tvTemp.setText(info.getTemp() + "°C");
        tvWeatherText.setText(info.getText());

        // 设置天气emoji图标
        String icon = getWeatherIcon(info.getText());
        TextView iconTv = findViewById(R.id.tv_weather_icon);
        iconTv.setText(icon);

        // 体感温度
        if (info.getFeelsLike() != null) {
            tvFeelsLike.setText("体感 " + info.getFeelsLike() + "°C");
        }
        // 风力
        if (info.getWindScale() != null) {
            tvWind.setText(info.getWindScale() + "级");
        }
        // 湿度
        if (info.getHumidity() != null) {
            tvHumidity.setText(info.getHumidity() + "%");
        }
        // 能见度
        if (info.getVis() != null) {
            tvVisibility.setText(info.getVis() + "km");
        }

        Toast.makeText(this, "天气数据加载成功 ✅", Toast.LENGTH_SHORT).show();
    }

    /**
     * 根据天气文字返回对应的emoji图标
     */
    private String getWeatherIcon(String text) {
        if (text == null) return "🌈";
        switch (text) {
            case "晴": return "☀️";
            case "多云": return "⛅";
            case "阴": return "☁️";
            case "阵雨":
            case "小雨":
            case "中雨":
            case "大雨":
            case "暴雨": return "🌧️";
            case "雷阵雨":
            case "雷暴": return "⛈️";
            case "小雪":
            case "中雪":
            case "大雪":
            case "暴雪": return "❄️";
            case "雾":
            case "霾": return "🌫️";
            case "沙尘暴": return "🌪️";
            default: return "🌤️";
        }
    }

    /**
     * 显示错误信息，同时提供演示数据选项
     */
    private void showError(String msg) {
        runOnUiThread(() -> {
            tvTemp.setText("--°C");
            tvWeatherText.setText("加载失败");
            Toast.makeText(MainActivity.this, msg, Toast.LENGTH_LONG).show();

            // 网络失败时提供演示数据，方便在模拟器中测试
            new AlertDialog.Builder(this)
                    .setTitle("⚠️ 天气加载失败")
                    .setMessage(msg + "\n\n是否使用演示数据预览界面？")
                    .setPositiveButton("使用演示数据", (dialog, which) -> {
                        loadDemoData();
                    })
                    .setNegativeButton("重试", (dialog, which) -> {
                        loadWeather();
                    })
                    .show();
        });
    }

    /**
     * 加载演示数据（用于模拟器无网络时预览界面）
     */
    private void loadDemoData() {
        currentWeather = new WeatherInfo();
        currentWeather.setCity(cityManager.getDefaultCity() != null ? cityManager.getDefaultCity() : "北京");
        currentWeather.setTemp("25");
        currentWeather.setFeelsLike("27");
        currentWeather.setText("晴");
        currentWeather.setWindDir("东北风");
        currentWeather.setWindScale("3");
        currentWeather.setHumidity("45");
        currentWeather.setPressure("1013");
        currentWeather.setVis("16");
        currentWeather.setUpdateTime("2026-06-10T13:00+08:00");

        updateUI(currentWeather);
        Toast.makeText(this, "当前为演示数据（非真实天气）", Toast.LENGTH_LONG).show();
    }
}
