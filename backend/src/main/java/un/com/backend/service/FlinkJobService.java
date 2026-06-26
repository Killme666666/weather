package un.com.backend.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Flink 作业自动管理服务
 * 在应用启动时自动提交 Flink 流处理作业
 */
@Slf4j
@Service
public class FlinkJobService {

    @Value("${flink.auto-submit:false}")
    private boolean autoSubmit;

    @Value("${flink.jobmanager:flink-jobmanager}")
    private String jobManager;

    @Value("${flink.jar-path:}")
    private String jarPath;

    @Value("${flink.main-class:un.com.backend.flink.WeatherStreamJob}")
    private String mainClass;

    private static final String FLINK_BIN = "/opt/flink/bin/flink";

    /**
     * 应用启动后异步提交 Flink 作业
     */
    @Async
    @EventListener(ApplicationReadyEvent.class)
    public void autoSubmitJob() {
        if (!autoSubmit) {
            log.info("[Flink] 自动提交已禁用，跳过。设置 flink.auto-submit=true 启用");
            return;
        }

        log.info("[Flink] 等待 60 秒后检查 Flink 集群状态...");
        try {
            Thread.sleep(60_000);
        } catch (InterruptedException e) {
            return;
        }

        try {
            // 检查是否有运行中的作业
            if (hasRunningJobs()) {
                log.info("[Flink] 已有运行中的作业，跳过提交");
                return;
            }

            // 查找 jar 文件
            String jar = findJar();
            if (jar == null) {
                log.warn("[Flink] 未找到作业 jar 文件，跳过自动提交");
                return;
            }

            // 提交作业
            log.info("[Flink] 开始自动提交作业: {}", jar);
            String jobId = submitJob(jar);

            if (jobId != null) {
                log.info("[Flink] 作业提交成功！JobID: {}", jobId);
            } else {
                log.warn("[Flink] 作业提交失败");
            }
        } catch (Exception e) {
            log.error("[Flink] 自动提交作业异常: {}", e.getMessage(), e);
        }
    }

    /**
     * 检查是否有运行中的作业
     */
    public boolean hasRunningJobs() {
        try {
            String output = executeOnContainer(FLINK_BIN, "list", "-r");
            return output.contains("RUNNING");
        } catch (Exception e) {
            log.error("[Flink] 检查作业状态失败: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 查找 jar 文件
     */
    public String findJar() {
        // 如果配置了 jar 路径，直接使用
        if (jarPath != null && !jarPath.isEmpty()) {
            return jarPath;
        }

        // 否则在容器中查找
        try {
            String output = executeOnContainer("/bin/sh", "-c",
                    "ls /opt/flink/usgs/*.jar 2>/dev/null | head -1");
            if (output != null && !output.trim().isEmpty()) {
                return output.trim();
            }
        } catch (Exception e) {
            log.error("[Flink] 查找 jar 文件失败: {}", e.getMessage());
        }
        return null;
    }

    /**
     * 提交 Flink 作业
     */
    public String submitJob(String jarPath) {
        try {
            String output = executeOnContainer(FLINK_BIN, "run", "-d",
                    "-c", mainClass, jarPath);
            return extractJobId(output);
        } catch (Exception e) {
            log.error("[Flink] 提交作业失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 取消 Flink 作业
     */
    public boolean cancelJob(String jobId) {
        try {
            executeOnContainer(FLINK_BIN, "cancel", jobId);
            return true;
        } catch (Exception e) {
            log.error("[Flink] 取消作业失败: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 获取运行中的作业 ID
     */
    public String getRunningJobId() {
        try {
            String output = executeOnContainer(FLINK_BIN, "list", "-r");
            return extractRunningJobId(output);
        } catch (Exception e) {
            log.error("[Flink] 获取作业 ID 失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 在 Flink 容器中执行命令
     */
    public String executeOnContainer(String... commands) throws Exception {
        String[] fullCommand = new String[commands.length + 3];
        fullCommand[0] = "docker";
        fullCommand[1] = "exec";
        fullCommand[2] = jobManager;
        System.arraycopy(commands, 0, fullCommand, 3, commands.length);

        ProcessBuilder pb = new ProcessBuilder(fullCommand);
        pb.redirectErrorStream(true);
        Process process = pb.start();

        BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
        StringBuilder output = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            output.append(line).append("\n");
        }
        process.waitFor();

        return output.toString();
    }

    /**
     * 从输出中提取 JobID
     */
    private String extractJobId(String output) {
        Pattern pattern = Pattern.compile("JobID\\s+(\\w{32})");
        Matcher matcher = pattern.matcher(output);
        return matcher.find() ? matcher.group(1) : null;
    }

    /**
     * 从作业列表中提取运行中的作业 ID
     */
    private String extractRunningJobId(String listOutput) {
        Pattern pattern = Pattern.compile("(\\w{32})\\s+.*RUNNING");
        Matcher matcher = pattern.matcher(listOutput);
        return matcher.find() ? matcher.group(1) : null;
    }
}
