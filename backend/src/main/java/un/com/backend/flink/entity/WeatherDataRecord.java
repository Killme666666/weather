package un.com.backend.flink.entity;

import java.io.Serializable;

/**
 * 实时气象观测数据记录 (POJO)
 */
public class WeatherDataRecord implements Serializable {
    private static final long serialVersionUID = 1L;

    private String stationId;
    private String cityName;
    private Long timestamp;
    private Double temperature;
    private Double windSpeed;
    private Double humidity;
    private Double pressure;

    public WeatherDataRecord() {
    }

    public WeatherDataRecord(String stationId, String cityName, Long timestamp, Double temperature, Double windSpeed, Double humidity, Double pressure) {
        this.stationId = stationId;
        this.cityName = cityName;
        this.timestamp = timestamp;
        this.temperature = temperature;
        this.windSpeed = windSpeed;
        this.humidity = humidity;
        this.pressure = pressure;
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

    public Double getTemperature() {
        return temperature;
    }

    public void setTemperature(Double temperature) {
        this.temperature = temperature;
    }

    public Double getWindSpeed() {
        return windSpeed;
    }

    public void setWindSpeed(Double windSpeed) {
        this.windSpeed = windSpeed;
    }

    public Double getHumidity() {
        return humidity;
    }

    public void setHumidity(Double humidity) {
        this.humidity = humidity;
    }

    public Double getPressure() {
        return pressure;
    }

    public void setPressure(Double pressure) {
        this.pressure = pressure;
    }

    @Override
    public String toString() {
        return "WeatherDataRecord{" +
                "stationId='" + stationId + '\'' +
                ", cityName='" + cityName + '\'' +
                ", timestamp=" + timestamp +
                ", temperature=" + temperature +
                ", windSpeed=" + windSpeed +
                ", humidity=" + humidity +
                ", pressure=" + pressure +
                '}';
    }
}
