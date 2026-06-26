package un.com.backend.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import un.com.backend.dto.Result;
import un.com.backend.service.FlinkJobService;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;

/**
 * Flink 作业管理控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/flink")
@RequiredArgsConstructor
public class FlinkController {

    private final FlinkJobService flinkJobService;

    @Value("${flink.jobmanager:flink-jobmanager}")
    private String jobManager;

    @Value("${flink.web.port:8090}")
    private int flinkWebPort;

    /**
     * 获取 Flink 集群状态
     */
    @GetMapping("/status")
    public Result<Map<String, Object>> getStatus() {
        try {
            Map<String, Object> status = new HashMap<>();

            // 直接从主机访问 Flink WebUI
            String overview = fetchFlinkOverview();

            status.put("taskmanagers", extractInt(overview, "taskmanagers"));
            status.put("slots-total", extractInt(overview, "slots-total"));
            status.put("slots-available", extractInt(overview, "slots-available"));
            status.put("jobs-finished", extractInt(overview, "jobs-finished"));
            status.put("jobs-failed", extractInt(overview, "jobs-failed"));
            status.put("flink-version", extractString(overview, "flink-version"));
            status.put("clusterReachable", true);

            // 检查运行中的作业
            String jobsList = fetchFlinkJobs();
            boolean hasRunning = jobsList.contains("RUNNING");
            status.put("jobs-running", hasRunning ? 1 : 0);

            return Result.success(status);
        } catch (Exception e) {
            log.error("获取 Flink 状态失败: {}", e.getMessage());
            Map<String, Object> errorStatus = new HashMap<>();
            errorStatus.put("taskmanagers", 0);
            errorStatus.put("slots-total", 0);
            errorStatus.put("slots-available", 0);
            errorStatus.put("jobs-running", 0);
            errorStatus.put("error", e.getMessage());
            errorStatus.put("clusterReachable", false);
            return Result.success(errorStatus);
        }
    }

    /**
     * 提交 Flink 作业
     */
    @PostMapping("/submit")
    public Result<Map<String, Object>> submitJob() {
        Map<String, Object> result = new HashMap<>();

        try {
            // 检查是否有运行中的作业
            if (flinkJobService.hasRunningJobs()) {
                result.put("success", false);
                result.put("message", "已有运行中的作业，请先取消后再提交");
                return Result.success(result);
            }

            // 查找 jar 文件
            String jar = flinkJobService.findJar();
            if (jar == null) {
                result.put("success", false);
                result.put("message", "未找到作业 jar 文件，请先打包并部署");
                return Result.success(result);
            }

            // 提交作业
            log.info("开始提交 Flink 作业: {}", jar);
            String jobId = flinkJobService.submitJob(jar);

            result.put("success", jobId != null);
            result.put("jobId", jobId);
            result.put("message", jobId != null ? "作业提交成功" : "作业提交失败");

            log.info("Flink 作业提交结果: {}", result);
            return Result.success(result);
        } catch (Exception e) {
            log.error("提交 Flink 作业失败: {}", e.getMessage(), e);
            result.put("success", false);
            result.put("message", "提交失败: " + e.getMessage());
            return Result.success(result);
        }
    }

    /**
     * 取消 Flink 作业
     */
    @PostMapping("/cancel")
    public Result<Map<String, Object>> cancelJob() {
        Map<String, Object> result = new HashMap<>();

        try {
            String jobId = flinkJobService.getRunningJobId();

            if (jobId == null) {
                result.put("success", false);
                result.put("message", "没有运行中的作业");
                return Result.success(result);
            }

            // 取消作业
            boolean cancelled = flinkJobService.cancelJob(jobId);

            result.put("success", cancelled);
            result.put("message", cancelled ? "作业已取消" : "取消失败");
            result.put("jobId", jobId);

            return Result.success(result);
        } catch (Exception e) {
            log.error("取消 Flink 作业失败: {}", e.getMessage(), e);
            result.put("success", false);
            result.put("message", "取消失败: " + e.getMessage());
            return Result.success(result);
        }
    }

    /**
     * 从主机访问 Flink WebUI 获取集群概览
     */
    private String fetchFlinkOverview() throws Exception {
        URL url = new URL("http://localhost:" + flinkWebPort + "/overview");
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(5000);
        conn.setReadTimeout(5000);

        int responseCode = conn.getResponseCode();
        if (responseCode != 200) {
            throw new Exception("Flink WebUI 返回状态码: " + responseCode);
        }

        BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
        StringBuilder response = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            response.append(line);
        }
        reader.close();

        return response.toString();
    }

    /**
     * 从主机访问 Flink WebUI 获取作业列表
     */
    private String fetchFlinkJobs() throws Exception {
        URL url = new URL("http://localhost:" + flinkWebPort + "/jobs/overview");
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(5000);
        conn.setReadTimeout(5000);

        int responseCode = conn.getResponseCode();
        if (responseCode != 200) {
            throw new Exception("Flink WebUI 返回状态码: " + responseCode);
        }

        BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
        StringBuilder response = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            response.append(line);
        }
        reader.close();

        return response.toString();
    }

    // 辅助方法
    private int extractInt(String json, String key) {
        try {
            java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("\"" + key + "\"\\s*:\\s*(\\d+)");
            java.util.regex.Matcher matcher = pattern.matcher(json);
            return matcher.find() ? Integer.parseInt(matcher.group(1)) : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    private String extractString(String json, String key) {
        try {
            java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("\"" + key + "\"\\s*:\\s*\"([^\"]+)\"");
            java.util.regex.Matcher matcher = pattern.matcher(json);
            return matcher.find() ? matcher.group(1) : "";
        } catch (Exception e) {
            return "";
        }
    }
}
