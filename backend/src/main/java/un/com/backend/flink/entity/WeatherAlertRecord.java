package un.com.backend.flink.entity;

import java.io.Serializable;

/**
 * 极端天气告警记录 (POJO)
 */
public class WeatherAlertRecord implements Serializable {
    private static final long serialVersionUID = 1L;

    private String stationId;
    private String cityName;
    private Long timestamp;
    private String alertType; // "高温告警", "大风告警"
    private Double alertValue;
    private String message;

    public WeatherAlertRecord() {
    }

    public WeatherAlertRecord(String stationId, String cityName, Long timestamp, String alertType, Double alertValue, String message) {
        this.stationId = stationId;
        this.cityName = cityName;
        this.timestamp = timestamp;
        this.alertType = alertType;
        this.alertValue = alertValue;
        this.message = message;
    }

    // Getters and Setters
    public String getStationId() {
        return stationId;
    }

    public void setStationId(String stationId) {
        this.stationId = stationId;
    }

    public String getCityName() {
        return cityName;
    }

    public void setCityName(String cityName) {
        this.cityName = cityName;
    }

    public Long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Long timestamp) {
        this.timestamp = timestamp;
    }

    public String getAlertType() {
        return alertType;
    }

    public void setAlertType(String alertType) {
        this.alertType = alertType;
    }

    public Double getAlertValue() {
        return alertValue;
    }

    public void setAlertValue(Double alertValue) {
        this.alertValue = alertValue;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    @Override
    public String toString() {
        return "WeatherAlertRecord{" +
                "stationId='" + stationId + '\'' +
                ", cityName='" + cityName + '\'' +
                ", timestamp=" + timestamp +
                ", alertType='" + alertType + '\'' +
                ", alertValue=" + alertValue +
                ", message='" + message + '\'' +
                '}';
    }
}
