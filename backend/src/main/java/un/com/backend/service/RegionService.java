package un.com.backend.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import un.com.backend.repository.AlertSubscriptionRepository;

import javax.annotation.PostConstruct;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

/**
 * 区域管理服务 - 统一管理区域数据
 */
@Slf4j
@Service
public class RegionService {

    private static final String DATA_FILE = "data/regions.json";
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final List<Map<String, Object>> regions = new CopyOnWriteArrayList<>();

    @Autowired(required = false)
    private AlertSubscriptionRepository subscriptionRepository;

    @PostConstruct
    public void init() {
        loadFromFile();
    }

    public void loadFromFile() {
        File file = new File(DATA_FILE);
        if (file.exists()) {
            try {
                List<Map<String, Object>> data = objectMapper.readValue(file,
                        new TypeReference<List<Map<String, Object>>>() {
                        });
                regions.clear();
                regions.addAll(data);
                log.info("[RegionService] 加载了 {} 个区域", regions.size());
            } catch (IOException e) {
                log.warn("[RegionService] 加载区域数据失败: {}", e.getMessage());
            }
        }
    }

    public void saveToFile() {
        try {
            File file = new File(DATA_FILE);
            file.getParentFile().mkdirs();
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(file, regions);
            log.info("[RegionService] 保存了 {} 个区域", regions.size());
        } catch (IOException e) {
            log.error("[RegionService] 保存区域数据失败: {}", e.getMessage());
        }
    }

    public List<Map<String, Object>> getAllRegions() {
        return new ArrayList<>(regions);
    }

    public List<Map<String, Object>> getUserRegions(Long userId) {
        return regions.stream()
                .filter(r -> userId.toString().equals(String.valueOf(r.get("userId"))))
                .collect(Collectors.toList());
    }

    public Optional<Map<String, Object>> findByUserIdAndName(Long userId, String name) {
        return regions.stream()
                .filter(r -> userId.toString().equals(String.valueOf(r.get("userId")))
                        && name.equals(r.get("name")))
                .findFirst();
    }

    /**
     * 按 userId + name + province 查找区域（解决同名城市问题）
     */
    public Optional<Map<String, Object>> findByUserIdAndFullName(Long userId, String name, String province,
            String adm2) {
        return regions.stream()
                .filter(r -> userId.toString().equals(String.valueOf(r.get("userId")))
                        && name.equals(r.get("name"))
                        && Objects.equals(province, r.get("province"))
                        && Objects.equals(adm2, r.get("adm2")))
                .findFirst();
    }

    public Map<String, Object> addRegion(Map<String, Object> region) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("regionId", UUID.randomUUID().toString().substring(0, 8));
        r.put("userId", region.get("userId"));
        r.put("name", region.getOrDefault("name", "未命名"));
        r.put("province", region.get("province"));
        r.put("adm2", region.get("adm2"));
        r.put("centerLat", region.get("centerLat"));
        r.put("centerLng", region.get("centerLng"));
        r.put("radiusKm", region.getOrDefault("radiusKm", 100));
        r.put("description", region.getOrDefault("description", ""));
        r.put("sortOrder", regions.size());
        regions.add(r);
        saveToFile();
        return r;
    }

    public boolean deleteRegion(String regionId, Long userId) {
        boolean removed = regions.removeIf(r -> regionId.equals(r.get("regionId"))
                && userId.toString().equals(String.valueOf(r.get("userId"))));
        if (removed) {
            saveToFile();
            // 级联删除该区域关联的所有订阅，防止孤立数据残留
            if (subscriptionRepository != null) {
                try {
                    int count = subscriptionRepository.findByRegionId(regionId).size();
                    subscriptionRepository.deleteByRegionId(regionId);
                    log.info("[RegionService] 区域 {} 删除成功，已级联删除 {} 条关联订阅", regionId, count);
                } catch (Exception e) {
                    log.warn("[RegionService] 级联删除区域 {} 的订阅失败: {}", regionId, e.getMessage());
                }
            }
        }
        return removed;
    }

    public void reorderRegions(List<Map<String, Object>> orderData, Long userId) {
        String uid = userId.toString();
        // 只重排当前用户的区域
        List<Map<String, Object>> userRegions = regions.stream()
                .filter(r -> uid.equals(String.valueOf(r.get("userId"))))
                .collect(Collectors.toList());
        List<Map<String, Object>> otherRegions = regions.stream()
                .filter(r -> !uid.equals(String.valueOf(r.get("userId"))))
                .collect(Collectors.toList());
        // 按新顺序排列用户的区域
        List<Map<String, Object>> reordered = new ArrayList<>();
        for (Map<String, Object> item : orderData) {
            String regionId = String.valueOf(item.get("regionId"));
            userRegions.stream()
                    .filter(r -> regionId.equals(r.get("regionId")))
                    .findFirst()
                    .ifPresent(reordered::add);
        }
        // 保留未在 orderData 中的用户区域
        for (Map<String, Object> r : userRegions) {
            boolean found = orderData.stream()
                    .anyMatch(item -> String.valueOf(item.get("regionId")).equals(r.get("regionId")));
            if (!found)
                reordered.add(r);
        }
        regions.clear();
        regions.addAll(otherRegions);
        regions.addAll(reordered);
        saveToFile();
    }

    /**
     * 查找或创建用户的区域（支持省市区分同名城市）
     */
    public String findOrCreateRegion(Long userId, String cityName, String province, String adm2, Double latitude,
            Double longitude) {
        // 先按省市精确查找
        Optional<Map<String, Object>> existing = findByUserIdAndFullName(userId, cityName, province, adm2);
        if (existing.isPresent()) {
            return (String) existing.get().get("regionId");
        }
        // 兼容：仅按城市名查找（旧数据可能没有省市）
        existing = findByUserIdAndName(userId, cityName);
        if (existing.isPresent() && province == null) {
            return (String) existing.get().get("regionId");
        }

        // 创建新区域
        Map<String, Object> newRegion = new LinkedHashMap<>();
        newRegion.put("userId", userId);
        newRegion.put("name", cityName);
        newRegion.put("province", province);
        newRegion.put("adm2", adm2);
        newRegion.put("centerLat", latitude);
        newRegion.put("centerLng", longitude);
        newRegion.put("radiusKm", 50);
        String desc = (province != null ? province : "") + (adm2 != null ? adm2 : "") + cityName + "气象监测区域";
        newRegion.put("description", desc);

        Map<String, Object> created = addRegion(newRegion);
        String regionId = (String) created.get("regionId");
        log.info("[RegionService] 已为用户 {} 创建区域: {} {} {} (regionId: {})", userId, province, adm2, cityName, regionId);
        return regionId;
    }
}
