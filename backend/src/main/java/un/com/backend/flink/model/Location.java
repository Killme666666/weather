package un.com.backend.flink.model;

import java.io.Serializable;

/**
 * 地理位置信息
 */
public class Location implements Serializable {
    private static final long serialVersionUID = 1L;

    private String name;
    private Double longitude;
    private Double latitude;
    private String country;
    private String province;
    private String city;
    private String district;

    public Location() {
    }

    // Getters and Setters
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }

    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }

    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }

    public String getProvince() { return province; }
    public void setProvince(String province) { this.province = province; }

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }
}
