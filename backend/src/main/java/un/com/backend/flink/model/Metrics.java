package un.com.backend.flink.model;

import java.io.Serializable;

/**
 * 灾害指标数据
 */
public class Metrics implements Serializable {
    private static final long serialVersionUID = 1L;

    private Double magnitude;
    private Double depth;
    private Double windSpeed;
    private Double rainfall;
    private Double temperature;
    private Double visibility;
    private Integer aqi;

    public Metrics() {
    }

    public Double getMagnitude() { return magnitude; }
    public void setMagnitude(Double magnitude) { this.magnitude = magnitude; }

    public Double getDepth() { return depth; }
    public void setDepth(Double depth) { this.depth = depth; }

    public Double getWindSpeed() { return windSpeed; }
    public void setWindSpeed(Double windSpeed) { this.windSpeed = windSpeed; }

    public Double getRainfall() { return rainfall; }
    public void setRainfall(Double rainfall) { this.rainfall = rainfall; }

    public Double getTemperature() { return temperature; }
    public void setTemperature(Double temperature) { this.temperature = temperature; }

    public Double getVisibility() { return visibility; }
    public void setVisibility(Double visibility) { this.visibility = visibility; }

    public Integer getAqi() { return aqi; }
    public void setAqi(Integer aqi) { this.aqi = aqi; }
}
