package un.com.backend.flink.model;

import java.io.Serializable;

/**
 * 告警输出模型 - 符合开发计划 2.4 规范
 */
public class AlertEvent implements Serializable {
    private static final long serialVersionUID = 1L;

    private String alertId;
    private String eventId;
    private String disasterCategory;
    private String alertType;
    private String severity;
    private Integer level;
    private String title;
    private String message;
    private String suggestion;
    private Location location;
    private String occurrenceTime;
    private String alertTime;
    private String status;         // ACTIVE | UPDATED | CANCELLED
    private String updatedTime;
    private Boolean tsunamiRisk;
    private Integer populationAtRisk;

    public AlertEvent() {
    }

    // Getters and Setters
    public String getAlertId() { return alertId; }
    public void setAlertId(String alertId) { this.alertId = alertId; }

    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }

    public String getDisasterCategory() { return disasterCategory; }
    public void setDisasterCategory(String disasterCategory) { this.disasterCategory = disasterCategory; }

    public String getAlertType() { return alertType; }
    public void setAlertType(String alertType) { this.alertType = alertType; }

    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }

    public Integer getLevel() { return level; }
    public void setLevel(Integer level) { this.level = level; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getSuggestion() { return suggestion; }
    public void setSuggestion(String suggestion) { this.suggestion = suggestion; }

    public Location getLocation() { return location; }
    public void setLocation(Location location) { this.location = location; }

    public String getOccurrenceTime() { return occurrenceTime; }
    public void setOccurrenceTime(String occurrenceTime) { this.occurrenceTime = occurrenceTime; }

    public String getAlertTime() { return alertTime; }
    public void setAlertTime(String alertTime) { this.alertTime = alertTime; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getUpdatedTime() { return updatedTime; }
    public void setUpdatedTime(String updatedTime) { this.updatedTime = updatedTime; }

    public Boolean getTsunamiRisk() { return tsunamiRisk; }
    public void setTsunamiRisk(Boolean tsunamiRisk) { this.tsunamiRisk = tsunamiRisk; }

    public Integer getPopulationAtRisk() { return populationAtRisk; }
    public void setPopulationAtRisk(Integer populationAtRisk) { this.populationAtRisk = populationAtRisk; }
}
