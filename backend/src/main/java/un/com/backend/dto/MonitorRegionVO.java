package un.com.backend.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

/**
 * 监控区域 DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MonitorRegionVO {
    private String regionId;
    private String name;
    private Double centerLat;
    private Double centerLng;
    private Double radiusKm;
    private String description;
}
