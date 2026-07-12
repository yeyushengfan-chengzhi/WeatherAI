package com.example.weatherai.entity;

import org.json.JSONObject;

/**
 * 天气信息实体类
 * 对应和风天气API返回的数据结构
 */
public class WeatherInfo {

    // 基础信息
    private String city;           // 城市名称
    private String locationId;     // 和风天气城市ID

    // 实时天气数据
    private String temp;           // 温度，如 "25"
    private String feelsLike;      // 体感温度
    private String text;           // 天气描述，如"晴"、"多云"
    private String windDir;        // 风向
    private String windScale;      // 风力等级
    private String humidity;       // 湿度百分比
    private String pressure;       // 气压
    private String vis;            // 能见度
    private String updateTime;     // 更新时间

    public WeatherInfo() {}

    // --- getter & setter ---

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    public String getLocationId() { return locationId; }
    public void setLocationId(String locationId) { this.locationId = locationId; }

    public String getTemp() { return temp; }
    public void setTemp(String temp) { this.temp = temp; }

    public String getFeelsLike() { return feelsLike; }
    public void setFeelsLike(String feelsLike) { this.feelsLike = feelsLike; }

    public String getText() { return text; }
    public void setText(String text) { this.text = text; }

    public String getWindDir() { return windDir; }
    public void setWindDir(String windDir) { this.windDir = windDir; }

    public String getWindScale() { return windScale; }
    public void setWindScale(String windScale) { this.windScale = windScale; }

    public String getHumidity() { return humidity; }
    public void setHumidity(String humidity) { this.humidity = humidity; }

    public String getPressure() { return pressure; }
    public void setPressure(String pressure) { this.pressure = pressure; }

    public String getVis() { return vis; }
    public void setVis(String vis) { this.vis = vis; }

    public String getUpdateTime() { return updateTime; }
    public void setUpdateTime(String updateTime) { this.updateTime = updateTime; }

    /**
     * 生成给AI看的天气摘要字符串
     */
    public String toAiSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append("当前城市：").append(city).append("\n");
        sb.append("温度：").append(temp).append("°C");
        if (feelsLike != null && !feelsLike.isEmpty()) {
            sb.append("，体感").append(feelsLike).append("°C");
        }
        sb.append("\n");
        sb.append("天气：").append(text).append("\n");
        if (windDir != null) sb.append("风向：").append(windDir).append("\n");
        if (windScale != null) sb.append("风力：").append(windScale).append("级\n");
        if (humidity != null) sb.append("湿度：").append(humidity).append("%\n");
        if (vis != null) sb.append("能见度：").append(vis).append("公里\n");
        return sb.toString();
    }

    /**
     * 将天气数据序列化为JSON字符串（用于SQLite缓存）
     */
    public String toCacheJson() {
        try {
            JSONObject json = new JSONObject();
            json.put("city", city != null ? city : "");
            json.put("locationId", locationId != null ? locationId : "");
            json.put("temp", temp != null ? temp : "");
            json.put("feelsLike", feelsLike != null ? feelsLike : "");
            json.put("text", text != null ? text : "");
            json.put("windDir", windDir != null ? windDir : "");
            json.put("windScale", windScale != null ? windScale : "");
            json.put("humidity", humidity != null ? humidity : "");
            json.put("pressure", pressure != null ? pressure : "");
            json.put("vis", vis != null ? vis : "");
            json.put("updateTime", updateTime != null ? updateTime : "");
            return json.toString();
        } catch (Exception e) {
            e.printStackTrace();
            return "";
        }
    }

    /**
     * 从JSON字符串反序列化为WeatherInfo（用于读取缓存）
     *
     * @param json 缓存的JSON字符串
     * @return WeatherInfo对象，解析失败返回null
     */
    public static WeatherInfo fromCacheJson(String json) {
        try {
            JSONObject obj = new JSONObject(json);
            WeatherInfo info = new WeatherInfo();
            info.setCity(obj.optString("city", ""));
            info.setLocationId(obj.optString("locationId", ""));
            info.setTemp(obj.optString("temp", ""));
            info.setFeelsLike(obj.optString("feelsLike", ""));
            info.setText(obj.optString("text", ""));
            info.setWindDir(obj.optString("windDir", ""));
            info.setWindScale(obj.optString("windScale", ""));
            info.setHumidity(obj.optString("humidity", ""));
            info.setPressure(obj.optString("pressure", ""));
            info.setVis(obj.optString("vis", ""));
            info.setUpdateTime(obj.optString("updateTime", ""));
            return info;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }
}
