package un.com.backend.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import un.com.backend.service.WeatherDataService;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/weather")
public class WeatherController {

    @Autowired
    private WeatherDataService weatherDataService;

    @GetMapping("/update")
    public Map<String, Object> triggerUpdate() {
        Map<String, Object> result = new HashMap<>();
        try {
            boolean success = weatherDataService.forceUpdateGfsData();
            if (success) {
                result.put("success", true);
                result.put("message", "Data update successfully completed.");
            } else {
                result.put("success", false);
                result.put("message", "Data update failed. Please check backend logs.");
            }
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "Failed to trigger update: " + e.getMessage());
        }
        return result;
    }
}
