package un.com.backend.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.util.Map;

/**
 * 灾害事件响应 DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DisasterEventVO {
    private String eventId;
    private String source;
    private String disasterCategory;
    private String disasterName;
    private String severity;
    private Integer level;
    private LocationVO location;
    private String occurrenceTime;
    private ValidTimeVO validTime;
    private Map<String, Object> metrics;
    private PredictionVO prediction;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LocationVO {
        private String name;
        private Double longitude;
        private Double latitude;
        private String country;
        private String province;
        private String city;
        private String district;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ValidTimeVO {
        private String start;
        private String end;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PredictionVO {
        private String affectedArea;
        private Integer populationAtRisk;
        private Double confidenceLevel;
    }
}
