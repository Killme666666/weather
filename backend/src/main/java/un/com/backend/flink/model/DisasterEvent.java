package un.com.backend.flink.model;

import java.io.Serializable;
import java.util.Map;

/**
 * 统一灾害事件模型 - 符合开发计划 3.1 规范
 */
public class DisasterEvent implements Serializable {
    private static final long serialVersionUID = 1L;

    private String eventId;
    private String source;          // "usgs" | "qweather"
    private String disasterCategory; // EARTHQUAKE | TYPHOON | RAINSTORM 等
    private String disasterName;
    private String severity;        // RED | ORANGE | YELLOW | BLUE | INFO
    private Integer level;          // 1-5
    private Location location;
    private String occurrenceTime;
    private ValidTime validTime;
    private Metrics metrics;
    private Prediction prediction;
    private Map<String, Object> rawData;

    public DisasterEvent() {
    }

    // Getters and Setters
    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }

    public String getDisasterCategory() { return disasterCategory; }
    public void setDisasterCategory(String disasterCategory) { this.disasterCategory = disasterCategory; }

    public String getDisasterName() { return disasterName; }
    public void setDisasterName(String disasterName) { this.disasterName = disasterName; }

    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }

    public Integer getLevel() { return level; }
    public void setLevel(Integer level) { this.level = level; }

    public Location getLocation() { return location; }
    public void setLocation(Location location) { this.location = location; }

    public String getOccurrenceTime() { return occurrenceTime; }
    public void setOccurrenceTime(String occurrenceTime) { this.occurrenceTime = occurrenceTime; }

    public ValidTime getValidTime() { return validTime; }
    public void setValidTime(ValidTime validTime) { this.validTime = validTime; }

    public Metrics getMetrics() { return metrics; }
    public void setMetrics(Metrics metrics) { this.metrics = metrics; }

    public Prediction getPrediction() { return prediction; }
    public void setPrediction(Prediction prediction) { this.prediction = prediction; }

    public Map<String, Object> getRawData() { return rawData; }
    public void setRawData(Map<String, Object> rawData) { this.rawData = rawData; }
}
