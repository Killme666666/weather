package un.com.backend.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

/**
 * 台风路径点 DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TyphoonTrackVO {
    private String typhoonId;
    private String name;
    private String severity;
    private Integer level;
    private Double latitude;
    private Double longitude;
    private Double windSpeed;
    private Double pressure;
    private String moveDirection;
    private Double moveSpeed;
    private String timestamp;
    private boolean forecast;  // true=预测点, false=实况点
}
