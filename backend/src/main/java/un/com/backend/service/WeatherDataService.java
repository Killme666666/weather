package un.com.backend.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.amazonaws.auth.AWSStaticCredentialsProvider;
import com.amazonaws.auth.AnonymousAWSCredentials;
import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.AmazonS3ClientBuilder;
import com.amazonaws.services.s3.model.GetObjectRequest;
import com.amazonaws.services.s3.model.S3Object;
import com.amazonaws.services.s3.model.S3ObjectInputStream;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 3D 地球气象数据自动更新服务
 * 负责从 NOAA GFS 获取实时数据并转换为前端 JSON 格式
 */
@Slf4j
@Service
public class WeatherDataService {

    // 使用多线程池提高下载效率
    private final ExecutorService executorService = Executors.newFixedThreadPool(4);

    // 数据存储的基础路径，修改为项目根目录下的相对路径
    @Value("${weather.data.path:data/NOAA官网-3d地球数据}")
    private String dataPath;

    @Value("${weather.converter.path:tools/grib2json.jar}")
    private String converterPath;

    /**
     * 确保指定日期和周期的 GFS 数据存在
     * 如果不存在，尝试下载
     * 
     * @param datePath         "yyyy/MM/dd"
     * @param cycle            "00", "06", "12", "18"
     * @param requiredFilename Optional specific filename to check. If null, checks
     *                         wind-surface.
     */
    public boolean ensureGfsData(String datePath, String cycle, String requiredFilename) {
        try {
            // Parse date: 2023/10/25 -> 20231025
            String date = datePath.replace("/", "");

            // Get project root
            String userDir = System.getProperty("user.dir");
            File rootFile = new File(userDir);
            if (rootFile.getName().equalsIgnoreCase("backend")) {
                rootFile = rootFile.getParentFile();
            }
            String projectRoot = rootFile.getAbsolutePath();

            log.info("请求特定数据: Date={}, Cycle={}, File={}", date, cycle, requiredFilename);

            String yyyy = date.substring(0, 4);
            String mm = date.substring(4, 6);
            String dd = date.substring(6, 8);
            File targetDir = new File(projectRoot, "data/weather/" + yyyy + "/" + mm + "/" + dd);

            if (requiredFilename != null && !requiredFilename.isEmpty()) {
                File reqFile = new File(targetDir, requiredFilename);
                if (reqFile.exists() && reqFile.length() > 0) {
                    log.info("请求的文件已存在: {}", reqFile.getAbsolutePath());
                    return true;
                }
            } else {
                File checkFile = new File(targetDir, cycle + "00-wind-surface-level-gfs-1.0.json");
                if (checkFile.exists() && checkFile.length() > 0) {
                    log.info("核心数据已存在，跳过下载: {}", checkFile.getAbsolutePath());
                    return true;
                }
            }

            // Extract resolution from filename if possible
            String resolution = "1.0"; // default
            if (requiredFilename != null) {
                if (requiredFilename.contains("0.25"))
                    resolution = "0.25";
                else if (requiredFilename.contains("0.5"))
                    resolution = "0.5";
                else if (requiredFilename.contains("1.0"))
                    resolution = "1.0";
            }

            return processGfsCycle(projectRoot, date, cycle, resolution, requiredFilename, false);

        } catch (Exception e) {
            log.error("确保 GFS 数据失败: {}", e.getMessage());
            return false;
        }
    }

    // Overload for backward compatibility if needed, or just redirect
    public boolean ensureGfsData(String datePath, String cycle) {
        return ensureGfsData(datePath, cycle, null);
    }

    /**
     * 强制执行 GFS 数据更新
     * 尝试最近的3个周期 (current, -6h, -12h) 直到获取到数据为止
     */
    public boolean forceUpdateGfsData() {
        return forceUpdateGfsData(null);
    }

    public boolean forceUpdateGfsData(String requiredFilename) {
        log.info("接收到强制更新请求，开始尝试获取最新 GFS 数据... (Target: {})", requiredFilename);
        try {
            // 获取项目根目录
            String userDir = System.getProperty("user.dir");
            File rootFile = new File(userDir);
            if (rootFile.getName().equalsIgnoreCase("backend")) {
                rootFile = rootFile.getParentFile();
            }
            String projectRoot = rootFile.getAbsolutePath();

            ZonedDateTime now = ZonedDateTime.now(ZoneId.of("UTC"));

            // Detect resolution from filename
            String resolution = "1.0";
            if (requiredFilename != null) {
                if (requiredFilename.contains("0.25"))
                    resolution = "0.25";
                else if (requiredFilename.contains("0.5"))
                    resolution = "0.5";
            }

            // Only force full download if no specific file requested
            // If specific file requested, we use "on-demand" mode (force=false)
            boolean force = (requiredFilename == null);

            // 尝试最近4个周期 (增加尝试次数以覆盖跨天情况)
            for (int i = 0; i < 4; i++) {
                ZonedDateTime targetTime = now.minusHours(i * 6);
                String date = targetTime.format(DateTimeFormatter.ofPattern("yyyyMMdd"));
                int hour = targetTime.getHour();
                String cycle = (hour / 6 * 6 < 10 ? "0" : "") + (hour / 6 * 6);

                // 检查周期是否已就绪 (通常需要4小时生成数据)
                // 计算周期时间
                ZonedDateTime cycleTime = targetTime.withHour(Integer.parseInt(cycle)).withMinute(0).withSecond(0)
                        .withNano(0);
                long hoursSinceCycle = java.time.Duration.between(cycleTime, now).toHours();

                // 如果距离周期时间小于4小时，跳过 (避免无效请求)
                if (hoursSinceCycle < 4) {
                    log.info("周期 {}-{}z 距离现在仅 {} 小时 (通常需4小时)，跳过...", date, cycle, hoursSinceCycle);
                    continue;
                }

                log.info("尝试周期: 日期={}, 周期={}z (尝试 {}/4)", date, cycle, i + 1);

                if (processGfsCycle(projectRoot, date, cycle, resolution, requiredFilename, force)) {
                    log.info("周期 {}-{}z 更新成功！正在更新 'current' 目录...", date, cycle);
                    copyToCurrent(projectRoot, date, cycle);
                    return true;
                } else {
                    log.warn("周期 {}-{}z 获取失败或数据不完整，尝试下一个周期...", date, cycle);
                }
            }
            log.error("所有尝试均失败，无法获取有效 GFS 数据。");
            return false;
        } catch (Exception e) {
            log.error("强制更新过程发生异常: {}", e.getMessage(), e);
            return false;
        }
    }

    /**
     * 将下载的数据复制到 current 目录
     */
    private void copyToCurrent(String projectRoot, String date, String cycle) {
        String yyyy = date.substring(0, 4);
        String mm = date.substring(4, 6);
        String dd = date.substring(6, 8);
        File sourceDir = new File(projectRoot, "data/weather/" + yyyy + "/" + mm + "/" + dd);
        File currentDir = new File(projectRoot, "data/weather/current");

        if (!currentDir.exists())
            currentDir.mkdirs();

        File[] files = sourceDir.listFiles((dir, name) -> name.startsWith(cycle + "00-"));
        if (files == null)
            return;

        for (File f : files) {
            String suffix = f.getName().substring(4); // Remove "CC00" (4 chars)
            // But wait, filename is "0600-..." (4 digits + -)
            // Actually it is cycle + "00-"
            // cycle is 2 digits. so "0600-" is 5 chars.
            // Let's be safer.
            String targetName = "current" + f.getName().substring(4);
            // 0600-wind... -> current-wind...
            // substring(4) from "0600-wind" gives "-wind..."
            // "current" + "-wind..." = "current-wind..." -> Correct.

            try {
                copyFile(f, new File(currentDir, targetName));
            } catch (IOException e) {
                log.error("复制文件失败: {}", f.getName(), e);
            }
        }
        log.info("已更新 current 目录数据");
    }

    private boolean processGfsCycle(String projectRoot, String date, String cycle) {
        return processGfsCycle(projectRoot, date, cycle, "1.0", null, false);
    }

    /**
     * 处理特定周期的 GFS 数据 (使用 AWS S3)
     */
    private boolean processGfsCycle(String projectRoot, String date, String cycle, String resolutionStr,
            String requiredFilename,
            boolean force) {
        String bucketName = "noaa-gfs-bdp-pds";
        // Convert "1.0" -> "1p00", "0.25" -> "0p25", "0.5" -> "0p50"
        String resolution = "1p00";
        if ("0.25".equals(resolutionStr))
            resolution = "0p25";
        else if ("0.5".equals(resolutionStr))
            resolution = "0p50";

        // S3 Key 格式: gfs.YYYYMMDD/CC/atmos/gfs.tCCz.pgrb2.1p00.f000
        String s3KeyBase = String.format("gfs.%s/%s/atmos/gfs.t%sz.pgrb2.%s.f000", date, cycle, cycle, resolution);

        log.info("开始处理周期: {}, Resolution: {}, S3 Key: {}", cycle, resolution, s3KeyBase);

        AmazonS3 s3Client = AmazonS3ClientBuilder.standard()
                .withRegion("us-east-1")
                .withCredentials(new AWSStaticCredentialsProvider(new AnonymousAWSCredentials()))
                .build();

        // 1. 下载 IDX 文件
        File tmpDir = new File(projectRoot, "data/tmp");
        if (!tmpDir.exists())
            tmpDir.mkdirs();
        File idxFile = new File(tmpDir, "gfs." + date + ".t" + cycle + "z.idx");

        try {
            log.info("下载 IDX 文件...");
            downloadFromS3(s3Client, bucketName, s3KeyBase + ".idx", idxFile, null);
        } catch (Exception e) {
            log.warn("无法下载 IDX 文件 (可能该周期尚未生成或分辨率不支持): {}", e.getMessage());
            // Fallback to 0p25 if 1p00 fails? Or just return false.
            // Let's try 0p25 as fallback
            if (resolution.equals("1p00")) {
                log.info("尝试 fallback 到 0p25 分辨率...");
                resolution = "0p25";
                s3KeyBase = String.format("gfs.%s/%s/atmos/gfs.t%sz.pgrb2.%s.f000", date, cycle, cycle, resolution);
                try {
                    downloadFromS3(s3Client, bucketName, s3KeyBase + ".idx", idxFile, null);
                } catch (Exception ex) {
                    log.error("Fallback 也失败: {}", ex.getMessage());
                    return false;
                }
            } else {
                return false;
            }
        }

        // 2. 定义任务列表 (后缀名, 匹配 IDX 的正则表达式列表)
        // 注意：这里去掉了 "current-" 前缀
        List<Task> tasks = new ArrayList<>();

        // 地面数据
        tasks.add(new Task("wind-surface-level-gfs-1.0.json",
                List.of(":UGRD:10 m above ground:", ":VGRD:10 m above ground:")));
        tasks.add(new Task("temp-surface-level-gfs-1.0.json",
                List.of(":TMP:2 m above ground:")));
        tasks.add(new Task("relative_humidity-surface-level-gfs-1.0.json",
                List.of(":RH:2 m above ground:")));
        tasks.add(new Task("mean_sea_level_pressure-gfs-1.0.json",
                List.of(":PRMSL:mean sea level:")));
        tasks.add(new Task("total_precipitable_water-gfs-1.0.json",
                List.of(":PWAT:entire atmosphere")));
        tasks.add(new Task("total_cloud_water-gfs-1.0.json",
                List.of(":CWAT:entire atmosphere")));

        // 高空层级数据
        String[] levels = { "1000", "850", "700", "500", "250", "70", "10" };
        for (String lev : levels) {
            tasks.add(new Task("wind-isobaric-" + lev + "hPa-gfs-1.0.json",
                    List.of(":UGRD:" + lev + " mb:", ":VGRD:" + lev + " mb:")));

            // Add Temperature at isobaric levels
            tasks.add(new Task("temp-isobaric-" + lev + "hPa-gfs-1.0.json",
                    List.of(":TMP:" + lev + " mb:")));

            // Add Relative Humidity at isobaric levels
            tasks.add(new Task("relative_humidity-isobaric-" + lev + "hPa-gfs-1.0.json",
                    List.of(":RH:" + lev + " mb:")));

            // Add Ozone (Mixing Ratio) at isobaric levels
            tasks.add(new Task("ozone-isobaric-" + lev + "hPa-gfs-1.0.json",
                    List.of(":O3MR:" + lev + " mb:")));

            // Add Vertical Velocity
            tasks.add(new Task("vertical_velocity-isobaric-" + lev + "hPa-gfs-1.0.json",
                    List.of(":VVEL:" + lev + " mb:")));

            // Add Absolute Vorticity
            tasks.add(new Task("vorticity-isobaric-" + lev + "hPa-gfs-1.0.json",
                    List.of(":ABSV:" + lev + " mb:")));
        }

        // Additional Global Products
        // Total Precipitable Water
        tasks.add(new Task("total_precipitable_water-surface-level-gfs-1.0.json",
                List.of(":PWAT:entire atmosphere")));

        // Mean Sea Level Pressure
        tasks.add(new Task("mean_sea_level_pressure-surface-level-gfs-1.0.json",
                List.of(":PRMSL:mean sea level:")));

        // Total Cloud Water
        tasks.add(new Task("total_cloud_water-surface-level-gfs-1.0.json",
                List.of(":CWAT:entire atmosphere")));

        // Precipitation Rate (PRATE)
        tasks.add(new Task("precip-surface-level-gfs-1.0.json",
                List.of(":PRATE:surface:")));

        // Total Cloud Cover (TCDC)
        tasks.add(new Task("cloud-surface-level-gfs-1.0.json",
                List.of(":TCDC:entire atmosphere:")));

        // Vertical Velocity at surface (use 1000mb as proxy)
        tasks.add(new Task("vertical_velocity-surface-level-gfs-1.0.json",
                List.of(":VVEL:1000 mb:")));

        // Absolute Vorticity at surface (use 1000mb as proxy)
        tasks.add(new Task("vorticity-surface-level-gfs-1.0.json",
                List.of(":ABSV:1000 mb:")));

        // Total Ozone (TOZNE)
        tasks.add(new Task("total_ozone-gfs-1.0.json",
                List.of(":TOZNE:")));

        // Dew Point (DPT) - Surface
        tasks.add(new Task("dew_point-surface-level-gfs-1.0.json",
                List.of(":DPT:2 m above ground:")));

        // CAPE - Surface
        tasks.add(new Task("cape-surface-level-gfs-1.0.json",
                List.of(":CAPE:surface:")));

        // Gust - Surface
        tasks.add(new Task("gust-surface-level-gfs-1.0.json",
                List.of(":GUST:surface:")));

        // Visibility - Surface
        tasks.add(new Task("visibility-surface-level-gfs-1.0.json",
                List.of(":VIS:surface:")));

        // Snow Depth (WEASD) - Surface
        tasks.add(new Task("snow_depth-surface-level-gfs-1.0.json",
                List.of(":WEASD:surface:")));

        // Snow Cover (CSNOW) - Surface
        tasks.add(new Task("snow_cover-surface-level-gfs-1.0.json",
                List.of(":CSNOW:surface:")));

        // Ice Cover (ICEC) - Surface
        tasks.add(new Task("ice_cover-surface-level-gfs-1.0.json",
                List.of(":ICEC:surface:")));

        // Ice Thickness (ICETK) - Surface
        tasks.add(new Task("ice_thickness-surface-level-gfs-1.0.json",
                List.of(":ICETK:surface:")));

        // Primary Wave Direction (DIRPW) - Surface (Alternative)
        // tasks.add(new Task("waves_primary-surface-level-gfs-1.0.json",
        // List.of(":DIRPW:surface:")));

        // Adjust task filenames for resolution
        if (!"1.0".equals(resolutionStr) && !"1p00".equals(resolutionStr)) {
            String suffix = "-" + resolutionStr.replace("p", ".") + ".json";
            for (Task t : tasks) {
                t.filename = t.filename.replace("-1.0.json", suffix);
            }
        }

        boolean allSuccess = true;

        // 准备目标目录: data/weather/{yyyy}/{mm}/{dd} (在项目根目录下，与 frontend 同级)
        String yyyy = date.substring(0, 4);
        String mm = date.substring(4, 6);
        String dd = date.substring(6, 8);
        File targetDir = new File(projectRoot, "data/weather/" + yyyy + "/" + mm + "/" + dd);
        if (!targetDir.exists())
            targetDir.mkdirs();

        // 如果 requiredFilename 不为空，我们在主线程中只处理这一个，
        // 且不再提交后台任务，避免不必要的下载。
        // 但 force == true 时（定时任务），我们还是全部同步处理以保证完整性。

        List<Task> foregroundTasks = new ArrayList<>();
        List<Task> backgroundTasks = new ArrayList<>();

        // Use final variables for lambda
        final String finalResolution = resolution;
        final String finalS3KeyBase = s3KeyBase;

        if (!force && requiredFilename != null && !requiredFilename.isEmpty()) {
            // Find the required task
            Task reqTask = null;
            // Handle cycle prefix in requiredFilename (e.g. "0600-wind...")
            String pureFilename = requiredFilename;
            if (pureFilename.startsWith(cycle + "00-")) {
                pureFilename = pureFilename.substring(5);
            }

            for (Task t : tasks) {
                if (t.filename.equals(pureFilename) || t.filename.equals(requiredFilename)) {
                    reqTask = t;
                    break;
                }
            }

            if (reqTask != null) {
                log.info("优先处理请求的文件: {}", reqTask.filename);
                foregroundTasks.add(reqTask);
                // Do NOT add others to background when specific file is requested
                // to prevent excessive downloads as per user request.
                log.info("按需下载模式：仅下载请求的文件，跳过其他文件的后台下载。");
            } else {
                // Not found? Process all synchronously just in case
                foregroundTasks.addAll(tasks);
            }
        } else {
            // Force update or no specific file: process all synchronously or split
            // For force update, we want everything.
            // For normal full cycle check (requiredFilename == null), we might want split.
            // But currently ensureGfsData(date, cycle) calls with null.
            // If it's a scheduled update, we want everything.
            // If it's a frontend "check if cycle exists" request, maybe we only need one?
            // Assuming force=true implies we want everything.
            // If force=false and requiredFilename=null, it might be a general check.

            // Current logic for split:
            foregroundTasks.addAll(tasks);
        }

        // Process foreground tasks in parallel using CompletableFuture
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failCount = new AtomicInteger(0);

        List<CompletableFuture<Void>> futures = new ArrayList<>();
        for (Task task : foregroundTasks) {
            CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                if (processSingleTask(task, projectRoot, date, cycle, finalResolution, idxFile, finalS3KeyBase,
                        s3Client,
                        bucketName, tmpDir, targetDir, force)) {
                    successCount.incrementAndGet();
                } else {
                    failCount.incrementAndGet();
                }
            }, executorService);
            futures.add(future);
        }

        // Wait for all foreground tasks to complete
        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

        if (failCount.get() > 0) {
            allSuccess = false;
            log.warn("部分任务处理失败: 成功={}, 失败={}", successCount.get(), failCount.get());
        } else {
            log.info("所有任务处理完成: 成功={}", successCount.get());
        }

        // Submit background tasks
        if (!backgroundTasks.isEmpty()) {
            log.info("提交 {} 个任务到后台处理...", backgroundTasks.size());
            executorService.submit(() -> {
                for (Task task : backgroundTasks) {
                    processSingleTask(task, projectRoot, date, cycle, finalResolution, idxFile, finalS3KeyBase,
                            s3Client,
                            bucketName, tmpDir, targetDir, force);
                }
                // Clean up idx file after ALL tasks are done
                // Since this block executes after all background tasks in the loop are finished
                // (it is a single runnable)
                // we can safely delete the idxFile here, provided no other concurrent process
                // is using it.
                // Given the file name includes cycle/date, it is specific to this batch.
                if (idxFile.exists()) {
                    try {
                        // idxFile.delete(); // Commented out to be safe, or enable if sure.
                        // Let's enable it for cleanup as requested.
                        idxFile.delete();
                        log.info("Deleted temporary IDX file: {}", idxFile.getName());
                    } catch (Exception e) {
                        log.warn("Failed to delete IDX file: {}", e.getMessage());
                    }
                }
            });
        } else {
            // If all tasks were foreground (sync), we can clean up
            if (idxFile.exists())
                idxFile.delete();
        }

        return allSuccess;
    }

    private boolean processSingleTask(Task task, String projectRoot, String date, String cycle, String finalResolution,
            File idxFile, String s3KeyBase, AmazonS3 s3Client, String bucketName, File tmpDir, File targetDir,
            boolean force) {
        String targetName = cycle + "00-" + task.filename;
        File outputJson = new File(targetDir, targetName);

        // 如果不是强制更新，且文件已存在且大小不为0，则跳过
        if (!force && outputJson.exists() && outputJson.length() > 0) {
            return true;
        }

        // 使用线程安全的临时文件名（添加线程ID和时间戳）
        String threadId = String.valueOf(Thread.currentThread().getId());
        File tempGribFile = new File(tmpDir, "temp_" + threadId + "_" + task.filename + ".grib2");

        try {
            // 解析 IDX 获取字节范围
            List<long[]> ranges = parseIdx(idxFile, task.patterns);
            if (ranges.isEmpty()) {
                log.debug("未找到匹配的数据: {}", task.filename);
                return false;
            }

            // 下载指定范围的数据并合并
            downloadRangesFromS3(s3Client, bucketName, s3KeyBase, ranges, tempGribFile);

            // 转换并同步
            convertGribToJson(tempGribFile, outputJson);
            log.debug("已生成数据文件: {}", outputJson.getName());
            return true;

        } catch (Exception e) {
            log.debug("产品 {} 处理失败: {}", task.filename, e.getMessage());
            return false;
        } finally {
            if (tempGribFile.exists()) {
                tempGribFile.delete();
            }
        }
    }

    private static class Task {
        String filename;
        List<String> patterns;

        public Task(String filename, List<String> patterns) {
            this.filename = filename;
            this.patterns = patterns;
        }
    }

    private List<long[]> parseIdx(File idxFile, List<String> patterns) throws IOException {
        List<long[]> ranges = new ArrayList<>();
        List<IdxEntry> entries = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(new FileReader(idxFile))) {
            String line;
            while ((line = reader.readLine()) != null) {
                // Format: 1:0:d=2023102500:UGRD:10 m above ground:anl:
                String[] parts = line.split(":");
                if (parts.length < 3)
                    continue;
                long offset = Long.parseLong(parts[1]);
                entries.add(new IdxEntry(offset, line));
            }
        }

        // Calculate lengths
        for (int i = 0; i < entries.size(); i++) {
            IdxEntry entry = entries.get(i);
            long nextOffset = (i + 1 < entries.size()) ? entries.get(i + 1).offset : -1; // -1 means until end (unknown
                                                                                         // length unless file size
                                                                                         // known, but usually GRIB
                                                                                         // messages are contiguous)
            // Wait, for S3 Range, we need exact end.
            // If it's the last entry, we might not know the length from IDX alone.
            // However, usually we can just fetch a large chunk or skip the last one if it's
            // not important.
            // Or we can assume a reasonable max size.
            // Let's assume we don't pick the very last metadata lines if they exist.
            // For now, if nextOffset is -1, we can't easily determine length without HEAD
            // object.
            // But GFS idx usually covers all data.
            entry.length = (nextOffset != -1) ? (nextOffset - entry.offset) : 0;
        }

        // Match patterns
        for (String pattern : patterns) {
            for (IdxEntry entry : entries) {
                if (entry.line.contains(pattern)) {
                    if (entry.length > 0) {
                        ranges.add(new long[] { entry.offset, entry.offset + entry.length - 1 });
                    } else {
                        // Last entry case: fetch until end?
                        // S3 supports "bytes=start-"
                        ranges.add(new long[] { entry.offset, -1 });
                    }
                }
            }
        }

        // Sort ranges
        ranges.sort(Comparator.comparingLong(o -> o[0]));
        return ranges;
    }

    private static class IdxEntry {
        long offset;
        long length;
        String line;

        public IdxEntry(long offset, String line) {
            this.offset = offset;
            this.line = line;
        }
    }

    private void downloadFromS3(AmazonS3 s3Client, String bucket, String key, File targetFile, String range) {
        GetObjectRequest request = new GetObjectRequest(bucket, key);
        if (range != null) {
            String[] parts = range.split("-");
            long start = Long.parseLong(parts[0]);
            long end = parts.length > 1 ? Long.parseLong(parts[1]) : -1;
            if (end != -1)
                request.setRange(start, end);
            else
                request.setRange(start); // From start to end of file
        }

        S3Object object = s3Client.getObject(request);
        try (S3ObjectInputStream is = object.getObjectContent();
                FileOutputStream fos = new FileOutputStream(targetFile)) {
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = is.read(buffer)) != -1) {
                fos.write(buffer, 0, bytesRead);
            }
        } catch (IOException e) {
            throw new RuntimeException("Download failed", e);
        }
    }

    private void downloadRangesFromS3(AmazonS3 s3Client, String bucket, String key, List<long[]> ranges,
            File targetFile) {
        try (FileOutputStream fos = new FileOutputStream(targetFile)) {
            for (long[] range : ranges) {
                GetObjectRequest request = new GetObjectRequest(bucket, key);
                if (range[1] != -1)
                    request.setRange(range[0], range[1]);
                else
                    request.setRange(range[0]); // to end

                S3Object object = s3Client.getObject(request);
                try (S3ObjectInputStream is = object.getObjectContent()) {
                    byte[] buffer = new byte[8192];
                    int bytesRead;
                    while ((bytesRead = is.read(buffer)) != -1) {
                        fos.write(buffer, 0, bytesRead);
                    }
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("Range download failed", e);
        }
    }

    /**
     * 自动更新任务
     * 每 2 小时执行一次，确保能及时获取 GFS 最新发布的数据（00, 06, 12, 18 UTC）
     * GFS 数据通常在周期时间后 3.5 - 5 小时内完全可用
     */
    @Scheduled(cron = "0 0 0/2 * * *")
    public void autoUpdateGfsData() {
        log.info("执行定时数据更新任务...");
        forceUpdateGfsData();
    }

    private void copyFile(File source, File dest) throws IOException {
        try (InputStream is = new FileInputStream(source);
                OutputStream os = new FileOutputStream(dest)) {
            byte[] buffer = new byte[8192];
            int length;
            while ((length = is.read(buffer)) > 0) {
                os.write(buffer, 0, length);
            }
        }
    }

    private void downloadFile(String urlStr, File targetFile) throws IOException {
        log.info("正在从 NOAA 下载数据: {}", urlStr);
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(30000);

        try (InputStream in = conn.getInputStream();
                FileOutputStream out = new FileOutputStream(targetFile)) {
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = in.read(buffer)) != -1) {
                out.write(buffer, 0, bytesRead);
            }
        }
        log.info("下载完成，文件大小: {} bytes, 保存位置: {}", targetFile.length(), targetFile.getAbsolutePath());
    }

    private void convertGribToJson(File gribFile, File jsonFile) {
        log.info("正在调用外部转换工具...");

        try {
            // 获取项目根目录
            String userDir = System.getProperty("user.dir");
            File rootFile = new File(userDir);
            if (rootFile.getName().equalsIgnoreCase("backend")) {
                rootFile = rootFile.getParentFile();
            }
            String projectRoot = rootFile.getAbsolutePath();

            File jarFile = new File(projectRoot, converterPath);
            if (!jarFile.exists()) {
                log.error("转换工具不存在: {}", jarFile.getAbsolutePath());
                log.info("请确保 {} 路径下存在 grib2json.jar 工具", jarFile.getAbsolutePath());
                return;
            }

            // 确保输入文件存在
            if (!gribFile.exists()) {
                log.warn("输入 GRIB2 文件不存在，跳过转换: {}", gribFile.getAbsolutePath());
                return;
            }

            // 使用 canonical path 避免中文路径编码问题
            String jarPath = jarFile.getCanonicalPath();
            String gribPath = gribFile.getCanonicalPath();
            String jsonPath = jsonFile.getCanonicalPath();

            // 执行转换命令: java -jar grib2json.jar -d -n -o output.json input.grib2
            ProcessBuilder pb = new ProcessBuilder(
                    "java", "-jar", jarPath,
                    "-d", "-n",
                    "-o", jsonPath,
                    gribPath);

            pb.redirectErrorStream(true);
            // 设置工作目录
            pb.directory(gribFile.getParentFile());

            Process process = pb.start();

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    // 只记录警告和错误，减少日志量
                    if (line.contains("WARN") || line.contains("ERROR") || line.contains("Exception")) {
                        log.warn("[grib2json] {}", line);
                    }
                }
            }

            int exitCode = process.waitFor();
            if (exitCode == 0) {
                log.info("GRIB2 转换 JSON 成功: {}", jsonFile.getName());
            } else {
                log.error("GRIB2 转换 JSON 失败，退出码: {}, 文件: {}", exitCode, gribFile.getName());
            }

        } catch (Exception e) {
            log.error("转换过程中出现异常: {}", e.getMessage());
        }
    }
}
