package un.com.backend.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import un.com.backend.service.WeatherDataService;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import javax.servlet.http.HttpServletRequest;
import java.io.File;
import java.nio.charset.StandardCharsets;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
public class WeatherResourceController {

    @Autowired
    private WeatherDataService weatherDataService;

    @GetMapping("/earth/data/weather/**")
    public ResponseEntity<Resource> getWeatherResource(HttpServletRequest request,
            @RequestParam(required = false) Double north,
            @RequestParam(required = false) Double south,
            @RequestParam(required = false) Double east,
            @RequestParam(required = false) Double west,
            @RequestParam(required = false) String _force) {
        try {
            // Extract path from request
            String requestUri = request.getRequestURI();
            int index = requestUri.indexOf("/earth/data/weather/");
            if (index == -1) {
                log.warn("[WeatherResource] 无法解析路径: {}", requestUri);
                return ResponseEntity.notFound().build();
            }
            String path = requestUri.substring(index);

            // Get project root
            String userDir = System.getProperty("user.dir");
            File rootFile = new File(userDir);
            if (rootFile.getName().equalsIgnoreCase("backend")) {
                rootFile = rootFile.getParentFile();
            }

            String relativePath = path.substring("/earth/".length()); // "data/weather/..."

            // Prevent directory traversal
            if (path.contains("..")) {
                return ResponseEntity.badRequest().build();
            }

            File resourceFile = new File(rootFile, relativePath);
            log.info("[WeatherResource] requestUri={}, rootFile={}, resourceFile={}, exists={}",
                    requestUri, rootFile.getAbsolutePath(), resourceFile.getAbsolutePath(), resourceFile.exists());

            if (!resourceFile.exists()) {
                // Try to download on demand
                String relPath = path.substring("/earth/data/weather/".length());
                // relPath: "2023/10/25/0000-wind..." or "current/current-wind..."

                String datePath;
                String filename;

                int lastSlash = relPath.lastIndexOf('/');
                if (lastSlash > 0) {
                    datePath = relPath.substring(0, lastSlash);
                    filename = relPath.substring(lastSlash + 1);

                    boolean success = false;
                    if ("current".equals(datePath)) {
                        String strippedFilename = filename;
                        if (strippedFilename.startsWith("current-")) {
                            strippedFilename = strippedFilename.substring(8);
                        }
                        success = weatherDataService.forceUpdateGfsData(strippedFilename);
                    } else {
                        // Historical: extract cycle from filename (0000-wind... -> 00)
                        if (filename.matches("\\d{4}-.*")) {
                            String cycle = filename.substring(0, 2);

                            // Parse requested resolution
                            String requestedRes = "1.0";
                            if (filename.contains("0.25"))
                                requestedRes = "0.25";
                            else if (filename.contains("0.5"))
                                requestedRes = "0.5";
                            else if (filename.contains("1.0"))
                                requestedRes = "1.0";

                            // Define fallback order
                            java.util.List<String> resFallback = new java.util.ArrayList<>();
                            if ("0.25".equals(requestedRes)) {
                                resFallback.add("0.25");
                                resFallback.add("0.5");
                                resFallback.add("1.0");
                            } else if ("0.5".equals(requestedRes)) {
                                resFallback.add("0.5");
                                resFallback.add("1.0");
                            } else {
                                resFallback.add("1.0");
                            }

                            // Try resolutions for current cycle
                            for (String res : resFallback) {
                                String targetFilename = filename.replace("gfs-" + requestedRes, "gfs-" + res);
                                success = weatherDataService.ensureGfsData(datePath, cycle, targetFilename);
                                if (success) {
                                    if (!res.equals(requestedRes)) {
                                        System.out.println("Resolution Fallback: " + requestedRes + " -> " + res);
                                        String newPath = "/earth/data/weather/" + datePath + "/" + targetFilename;
                                        return ResponseEntity.status(307).location(java.net.URI.create(newPath))
                                                .build();
                                    }
                                    // If same resolution, break and serve file
                                    break;
                                }
                            }

                            if (!success) {
                                System.out.println("Download failed for " + datePath + " cycle " + cycle
                                        + ". Attempting fallback...");
                            }

                            // Smart Fallback Logic: Try cycles in reverse order (including previous day)
                            if (!success) {
                                int startCycle = Integer.parseInt(cycle);
                                // Parse datePath (yyyy/MM/dd)
                                java.time.LocalDate currentDate = java.time.LocalDate.parse(datePath,
                                        java.time.format.DateTimeFormatter.ofPattern("yyyy/MM/dd"));
                                int currentCycle = startCycle;

                                // Try fallback for previous cycles (up to 4 steps / 24 hours)
                                for (int i = 0; i < 4; i++) {
                                    currentCycle -= 6;
                                    if (currentCycle < 0) {
                                        currentCycle = 18;
                                        currentDate = currentDate.minusDays(1);
                                    }

                                    String newCycleStr = (currentCycle < 10 ? "0" : "") + currentCycle;
                                    String newDatePath = currentDate
                                            .format(java.time.format.DateTimeFormatter.ofPattern("yyyy/MM/dd"));

                                    // Try resolutions for fallback cycle
                                    for (String res : resFallback) {
                                        // Reconstruct filename: newCycle + "00" + suffix (with correct resolution)
                                        String suffix = filename.substring(4); // Remove "CC00"
                                        suffix = suffix.replace("gfs-" + requestedRes, "gfs-" + res);
                                        String newFilename = newCycleStr + "00" + suffix;

                                        System.out.println("Fallback attempt: " + newDatePath + " cycle " + newCycleStr
                                                + " file " + newFilename);

                                        boolean fallbackSuccess = weatherDataService.ensureGfsData(newDatePath,
                                                newCycleStr,
                                                newFilename);
                                        if (fallbackSuccess) {
                                            System.out.println("Fallback successful! Redirecting to " + newFilename);
                                            String newPath = "/earth/data/weather/" + newDatePath + "/" + newFilename;
                                            return ResponseEntity.status(307) // Temporary Redirect
                                                    .location(java.net.URI.create(newPath))
                                                    .build();
                                        }
                                    }
                                }
                                System.out.println("All fallbacks failed.");
                            }
                        }
                    }

                    // Re-check file existence
                    if (success && resourceFile.exists()) {
                        if (north != null && south != null && east != null && west != null) {
                            return sliceJson(resourceFile, north, south, east, west);
                        }
                        return serveFile(resourceFile);
                    }
                }
            } else {
                // 文件存在，检查是否需要更新
                boolean needUpdate = false;

                // 如果前端传递了 _force 参数，强制更新
                if (_force != null && !"0".equals(_force)) {
                    log.info("[WeatherResource] 收到 _force 参数，强制更新数据");
                    needUpdate = true;
                }
                // current目录下文件超过3小时自动更新
                else if (requestUri.contains("/current/")) {
                    long lastModified = resourceFile.lastModified();
                    long now = System.currentTimeMillis();
                    long hoursSinceModified = (now - lastModified) / (1000 * 60 * 60);

                    if (hoursSinceModified >= 3) {
                        log.info("[WeatherResource] current目录文件已过期({}小时)，尝试更新: {}", hoursSinceModified,
                                resourceFile.getName());
                        needUpdate = true;
                    }
                }

                if (needUpdate) {
                    String filename = resourceFile.getName();
                    boolean updated = weatherDataService.forceUpdateGfsData(filename);
                    if (updated) {
                        log.info("[WeatherResource] 数据已更新: {}", filename);
                        // 重新加载更新后的文件
                        resourceFile = new File(rootFile, relativePath);
                    }
                }

                if (north != null && south != null && east != null && west != null) {
                    return sliceJson(resourceFile, north, south, east, west);
                }
                return serveFile(resourceFile);
            }

            log.warn("[WeatherResource] 文件不存在且下载失败: {}", resourceFile.getAbsolutePath());
            return ResponseEntity.notFound().build();

        } catch (Exception e) {
            log.error("[WeatherResource] 异常", e);
            return ResponseEntity.internalServerError().build();
        }
    }

    private ResponseEntity<Resource> sliceJson(File file, Double north, Double south, Double east, Double west) {
        try {
            ObjectMapper mapper = new ObjectMapper();
            JsonNode root = mapper.readTree(file);

            if (!root.isArray()) {
                return serveFile(file);
            }

            ArrayNode newRoot = mapper.createArrayNode();

            for (JsonNode item : root) {
                JsonNode header = item.get("header");
                JsonNode data = item.get("data");

                if (header == null || data == null || !data.isArray()) {
                    newRoot.add(item);
                    continue;
                }

                double lo1 = header.get("lo1").asDouble();
                double la1 = header.get("la1").asDouble(); // Top (90)
                double dx = header.get("dx").asDouble();
                double dy = header.get("dy").asDouble();
                int nx = header.get("nx").asInt();
                int ny = header.get("ny").asInt();

                // Clamp bounds
                double n = Math.min(90, Math.max(-90, north));
                double s = Math.min(90, Math.max(-90, south));
                double w = west;
                double e = east;

                // Calculate row range (Lat)
                // Grid starts at la1 and goes down by dy
                // y = (la1 - lat) / dy
                int y0 = (int) Math.floor((la1 - n) / dy);
                int y1 = (int) Math.ceil((la1 - s) / dy);

                y0 = Math.max(0, y0);
                y1 = Math.min(ny - 1, y1);

                if (y0 > y1) {
                    // Should not happen if n > s. If it does, swap.
                    int temp = y0;
                    y0 = y1;
                    y1 = temp;
                }

                // Calculate col range (Lon)
                // Need to normalize lon to [lo1, lo1+360)
                double normW = (w - lo1 + 360) % 360;
                double normE = (e - lo1 + 360) % 360;

                int x0 = (int) Math.floor(normW / dx);
                int x1 = (int) Math.ceil(normE / dx);

                // Handle dateline / wrap
                boolean wrap = false;
                if (Math.abs(e - w) >= 360) {
                    x0 = 0;
                    x1 = nx - 1;
                } else if (normW > normE) {
                    // Wrap around case: 350 to 10.
                    // For simplicity, download full width (optimization tradeoff)
                    x0 = 0;
                    x1 = nx - 1;
                    wrap = true;
                } else {
                    x0 = Math.max(0, x0);
                    x1 = Math.min(nx - 1, x1);
                }

                // Slice data
                ArrayNode newData = mapper.createArrayNode();
                int newNx = x1 - x0 + 1;
                int newNy = y1 - y0 + 1;

                // Index (i, j) -> j * nx + i
                for (int j = y0; j <= y1; j++) {
                    int rowStart = j * nx;
                    for (int i = x0; i <= x1; i++) {
                        newData.add(data.get(rowStart + i));
                    }
                }

                // Update header
                ObjectNode newHeader = header.deepCopy();
                newHeader.put("nx", newNx);
                newHeader.put("ny", newNy);
                newHeader.put("la1", la1 - y0 * dy);
                newHeader.put("lo1", lo1 + x0 * dx);
                newHeader.put("la2", la1 - y1 * dy);
                newHeader.put("lo2", lo1 + x1 * dx);

                ObjectNode newItem = mapper.createObjectNode();
                newItem.set("header", newHeader);
                newItem.set("data", newData);
                newRoot.add(newItem);
            }

            String jsonStr = mapper.writeValueAsString(newRoot);
            ByteArrayResource resource = new ByteArrayResource(jsonStr.getBytes(StandardCharsets.UTF_8));

            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(resource);

        } catch (Exception e) {
            e.printStackTrace();
            return serveFile(file);
        }
    }

    private ResponseEntity<Resource> serveFile(File file) {
        Resource resource = new FileSystemResource(file);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .body(resource);
    }
}
