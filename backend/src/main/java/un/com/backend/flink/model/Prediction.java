package un.com.backend.flink.model;

import java.io.Serializable;

/**
 * 灾害预测信息
 */
public class Prediction implements Serializable {
    private static final long serialVersionUID = 1L;

    private String affectedArea;
    private Integer populationAtRisk;
    private Double confidenceLevel;

    public Prediction() {
    }

    public String getAffectedArea() { return affectedArea; }
    public void setAffectedArea(String affectedArea) { this.affectedArea = affectedArea; }

    public Integer getPopulationAtRisk() { return populationAtRisk; }
    public void setPopulationAtRisk(Integer populationAtRisk) { this.populationAtRisk = populationAtRisk; }

    public Double getConfidenceLevel() { return confidenceLevel; }
    public void setConfidenceLevel(Double confidenceLevel) { this.confidenceLevel = confidenceLevel; }
}
