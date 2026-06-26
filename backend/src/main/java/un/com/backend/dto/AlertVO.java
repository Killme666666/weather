package un.com.backend.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

/**
 * 告警响应 DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AlertVO {
    private String alertId;
    private String eventId;
    private String disasterCategory;
    private String alertType;
    private String severity;
    private Integer level;
    private String title;
    private String message;
    private String suggestion;
    private DisasterEventVO.LocationVO location;
    private String occurrenceTime;
    private String alertTime;
    private String status;
    private String updatedTime;
    private Boolean tsunamiRisk;
    private Integer populationAtRisk;
}
