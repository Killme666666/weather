package un.com.backend.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

/**
 * 统计概览 DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class StatisticsVO {
    /** 今日事件总数 */
    private long todayEventCount;
    /** 各等级告警数量 */
    private long redAlertCount;
    private long orangeAlertCount;
    private long yellowAlertCount;
    private long blueAlertCount;
    /** 今日地震次数 */
    private long todayEarthquakeCount;
    /** 活跃台风数 */
    private long activeTyphoonCount;
    /** 生效预警数 */
    private long activeWarningCount;
}

