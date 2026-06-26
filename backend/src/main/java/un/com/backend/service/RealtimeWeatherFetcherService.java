package un.com.backend.service;

import com.alibaba.fastjson.JSON;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import un.com.backend.flink.entity.WeatherDataRecord;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import java.util.*;

/**
 * 实时天气数据采集服务
 * 负责从公开的 Open-Meteo API 抓取真实城市气象数据，并推送到 Kafka 中
 * 同时提供模拟极端天气注入（大风、高温、低温）用于测试 Flink 告警
 */
@Slf4j
@Service
public class RealtimeWeatherFetcherService {

    @Value("${spring.kafka.bootstrap-servers:localhost:9092}")
    private String bootstrapServers;

    @Value("${weather.fetcher.auto-start:true}")
    private boolean autoStart;

    @Autowired(required = false)
    private HBaseService hbaseService;

    private KafkaProducer<String, String> producer;
    private final RestTemplate restTemplate = new RestTemplate();
    private boolean isRunning = false;
    private boolean testAlertMode = false; // 是否开启极端天气测试注入模式

    // 预定义城市列表 (站点ID, 城市名称, 纬度, 经度)
    private final List<CityConfig> cities = Arrays.asList(
            new CityConfig("BJ", "北京", 39.9042, 116.4074),
            new CityConfig("SH", "上海", 31.2304, 121.4737),
            new CityConfig("GZ", "广州", 23.1291, 113.2644),
            new CityConfig("SZ", "深圳", 22.5431, 114.0579),
            new CityConfig("CD", "成都", 30.5728, 104.0668),
            new CityConfig("WH", "武汉", 30.5928, 114.3055),
            new CityConfig("XA", "西安", 34.3416, 108.9398),
            new CityConfig("SY", "沈阳", 41.8057, 123.4315),
            new CityConfig("KM", "昆明", 25.0406, 102.7122),
            new CityConfig("HRB", "哈尔滨", 45.8038, 126.5350));

    @PostConstruct
    public void init() {
        Properties props = new Properties();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        props.put(ProducerConfig.RETRIES_CONFIG, 3);
        props.put(ProducerConfig.ACKS_CONFIG, "all");
        props.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, 5000);
        props.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 8000);
        // 连接 Kafka 失败时快速失败，不在构造阶段阻塞
        props.put(ProducerConfig.MAX_BLOCK_MS_CONFIG, 3000);

        log.info("[Kafka] 初始化 Producer, Bootstrap: {}", bootstrapServers);
        try {
            this.producer = new KafkaProducer<>(props);
            log.info("[Kafka] Producer 初始化成功。");
        } catch (Exception e) {
            log.warn("[Kafka] Producer 初始化失败（Kafka 不可达），数据采集功能暂不可用: {}", e.getMessage());
            this.producer = null;
        }

        // 自动启动数据采集
        if (autoStart && this.producer != null) {
            startFetcher();
            log.info("[Weather] 数据采集服务已自动启动 (auto-start=true)");
        }
    }

    public synchronized void startFetcher() {
        this.isRunning = true;
        log.info("实时天气采集器已启动。");
    }

    public synchronized void stopFetcher() {
        this.isRunning = false;
        log.info("实时天气采集器已停止。");
    }

    public boolean isRunning() {
        return this.isRunning;
    }

    public synchronized void toggleTestAlertMode(boolean enable) {
        this.testAlertMode = enable;
        log.info("测试极端数据注入模式状态修改为: {}", enable);
    }

    public boolean isTestAlertMode() {
        return this.testAlertMode;
    }

    /**
     * 定时任务：每 10 秒抓取一次天气数据（支持动态开启/关闭）
     */
    @Scheduled(fixedRate = 10000)
    public void fetchAndPublish() {
        if (!isRunning || producer == null) {
            return;
        }

        log.info("开始执行实时天气数据抓取任务 (模式: {})...", testAlertMode ? "极端天气注入模式" : "真实数据抓取模式");

        // 每次随机选择两个城市抓取，避免频繁调用 API 触发频率限制限制
        Collections.shuffle(cities);
        List<CityConfig> targetCities = cities.subList(0, 2);

        for (CityConfig city : targetCities) {
            try {
                WeatherDataRecord record = fetchWeatherDataFromApi(city);
                if (record != null) {
                    // 如果开启测试模式，则注入极端异常数据以触发 Flink 告警
                    if (testAlertMode) {
                        injectExtremeWeather(record);
                    }

                    String json = JSON.toJSONString(record);
                    ProducerRecord<String, String> kafkaRecord = new ProducerRecord<>("weather-stream",
                            record.getStationId(), json);
                    producer.send(kafkaRecord, (metadata, exception) -> {
                        if (exception != null) {
                            log.error("向 Kafka 推送气象数据失败: {}", exception.getMessage());
                        } else {
                            log.debug("成功推送数据到 Kafka: {} -> {}", record.getCityName(), json);
                        }
                    });
                }
            } catch (Exception e) {
                log.error("抓取城市 {} 天气发生异常: {}", city.name, e.getMessage());
            }
        }
    }

    private WeatherDataRecord fetchWeatherDataFromApi(CityConfig city) {
        // 使用 Open-Meteo 免费气象 API 获取当前的真实气温、湿度、风速和气压
        String url = String.format(
                "https://api.open-meteo.com/v1/forecast?latitude=%f&longitude=%f&current=temperature_2m,relative_humidity_2m,wind_speed_10m,surface_pressure",
                city.lat, city.lon);

        try {
            Map<String, Object> response = restTemplate.getForObject(url, Map.class);
            if (response != null && response.containsKey("current")) {
                Map<String, Object> current = (Map<String, Object>) response.get("current");

                Double temperature = ((Number) current.get("temperature_2m")).doubleValue();
                Double humidity = ((Number) current.get("relative_humidity_2m")).doubleValue();
                Double windSpeed = ((Number) current.get("wind_speed_10m")).doubleValue();
                Double pressure = ((Number) current.get("surface_pressure")).doubleValue();

                // Open-Meteo 风速单位默认为 km/h，转换为 m/s (1 m/s = 3.6 km/h)
                double windSpeedMs = Math.round((windSpeed / 3.6) * 10.0) / 10.0;

                return new WeatherDataRecord(
                        city.stationId,
                        city.name,
                        System.currentTimeMillis(),
                        temperature,
                        windSpeedMs,
                        humidity,
                        pressure);
            }
        } catch (Exception e) {
            log.warn("无法从 API 获取真实天气数据 (将使用本地随机生成降级方案): {}", e.getMessage());
            // API 报错降级：生成符合当地气候的随机数据
            return generateFallbackRecord(city);
        }
        return null;
    }

    private WeatherDataRecord generateFallbackRecord(CityConfig city) {
        Random rand = new Random();
        double baseTemp = 15.0;
        if ("HRB".equals(city.stationId))
            baseTemp = 5.0;
        if ("GZ".equals(city.stationId) || "SZ".equals(city.stationId))
            baseTemp = 26.0;

        double temp = Math.round((baseTemp + rand.nextDouble() * 10 - 5) * 10.0) / 10.0;
        double wind = Math.round((rand.nextDouble() * 8) * 10.0) / 10.0;
        double hum = Math.round((40 + rand.nextInt(40)) * 10.0) / 10.0;
        double press = Math.round((1005 + rand.nextInt(10)) * 10.0) / 10.0;

        return new WeatherDataRecord(
                city.stationId,
                city.name,
                System.currentTimeMillis(),
                temp,
                wind,
                hum,
                press);
    }

    private void injectExtremeWeather(WeatherDataRecord record) {
        // 随机注入极端高温或极端大风或极端低温
        Random rand = new Random();
        int type = rand.nextInt(3);
        if (type == 0) {
            // 极端高温
            record.setTemperature(42.5);
            log.info("【测试注入】对城市 {} 注入极端高温: 42.5 °C", record.getCityName());
        } else if (type == 1) {
            // 极端大风
            record.setWindSpeed(24.8);
            log.info("【测试注入】对城市 {} 注入极端大风: 24.8 m/s", record.getCityName());
        } else {
            // 极端低温
            record.setTemperature(-23.4);
            log.info("【测试注入】对城市 {} 注入极端严寒: -23.4 °C", record.getCityName());
        }
    }

    @PreDestroy
    public void cleanup() {
        if (producer != null) {
            producer.close();
        }
    }

    private static class CityConfig {
        String stationId;
        String name;
        double lat;
        double lon;

        public CityConfig(String stationId, String name, double lat, double lon) {
            this.stationId = stationId;
            this.name = name;
            this.lat = lat;
            this.lon = lon;
        }
    }
}
