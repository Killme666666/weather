# 气象监测平台 (Weather Monitoring Platform)

一个基于 Spring Boot + Vue.js 的综合气象监测平台，提供实时天气数据、台风预警、地震监测、空气质量分析、流计算处理等功能。

## ✨ 功能特性

### 🌤️ 核心功能
- **实时天气监控** - 获取全国各地区实时天气数据，支持分钟级更新
- **台风路径追踪** - 实时追踪台风路径、强度变化和预测轨迹
- **地震监测** - 对接 USGS 地震数据，实时展示全球地震信息
- **空气质量分析** - 展示 PM2.5、AQI、PM10 等空气质量指标
- **气象预警系统** - 自动推送暴雨、台风、寒潮等气象预警信息
- **历史数据查询** - 查询和对比历史气象数据，支持多维度统计

### 📊 数据可视化
- **交互式地图** - 基于百度地图的气象数据可视化，支持多图层切换
- **3D 地球视图** - 使用 D3.js 展示全球气象数据分布和洋流信息
- **趋势图表** - 使用 ECharts 展示气象趋势，支持多种图表类型
- **数据报表** - 生成气象统计报表，支持导出

### 🔐 系统管理
- **用户认证** - JWT 令牌认证系统，支持登录、注册、密码重置
- **权限管理** - 超级管理员和普通管理员权限分级
- **邮件通知** - 预警信息邮件推送，支持验证码发送
- **WebSocket 实时推送** - 预警信息实时通知，无需轮询
- **运维监控** - Flink、Kafka、HBase 服务状态监控

## 🛠️ 技术栈

### 后端技术
| 技术 | 版本 | 说明 |
|------|------|------|
| Java | 21 | 编程语言 |
| Spring Boot | 3.2.x | 应用框架 |
| Spring Security | 6.2.x | 安全框架 |
| Spring Data JPA | 3.2.x | 数据持久化 |
| MySQL | 8.0+ | 关系型数据库 |
| JWT (jjwt) | 0.11.5 | Token 认证 |
| Apache Flink | 1.18.x | 流计算引擎 |
| Apache Kafka | 3.6+ | 消息队列 |
| Apache HBase | 2.5+ | NoSQL 数据库 |
| WebSocket | - | 实时通信 |

### 前端技术
| 技术 | 版本 | 说明 |
|------|------|------|
| Vue 3 | 3.2.x | 核心框架 |
| Vue Router | 4.6.x | 路由管理 |
| Pinia | 2.1.x | 状态管理 |
| Element Plus | 2.13.x | UI 组件库 |
| Axios | 1.13.x | HTTP 客户端 |
| ECharts | 5.5.x | 图表库 |
| D3.js | 3.5.x | 地球可视化 |
| AJ-Captcha | 1.0.x | 滑块验证码 |

### 外部 API
| API | 用途 |
|-----|------|
| 和风天气 API | 天气数据、台风路径、气象预警 |
| USGS Earthquake API | 全球地震数据 |
| 百度地图 API | 地理编码、地图展示 |

## 📁 项目结构

```
weather/
├── backend/                         # Spring Boot 后端项目
│   ├── src/main/java/un/com/backend/
│   │   ├── controller/             # REST API 控制层（14个控制器）
│   │   │   ├── AuthController.java        # 认证接口
│   │   │   ├── WeatherController.java    # 天气接口
│   │   │   ├── EarthquakeController.java # 地震接口
│   │   │   ├── TyphoonController.java    # 台风接口
│   │   │   ├── WarningController.java    # 预警接口
│   │   │   └── FlinkController.java      # Flink 监控接口
│   │   ├── service/                # 业务逻辑层（20+ 服务类）
│   │   ├── repository/             # 数据访问层（JPA Repository）
│   │   ├── entity/                 # 数据库实体类
│   │   ├── dto/                    # 数据传输对象
│   │   ├── config/                 # 配置类（8个配置）
│   │   ├── security/               # JWT 安全模块
│   │   ├── collector/              # 数据采集器（3个采集器）
│   │   ├── flink/                  # Flink 流处理作业
│   │   │   ├── WeatherStreamJob.java     # 气象实时流处理
│   │   │   ├── DisasterStreamJob.java    # 灾害多源流处理
│   │   │   ├── operator/                 # 数据解析算子
│   │   │   ├── rule/                      # 规则引擎
│   │   │   └── sink/                      # HBase 数据输出
│   │   └── websocket/             # WebSocket 实时通信
│   ├── src/main/resources/
│   │   ├── application.properties # 应用配置
│   │   └── static/                # 静态资源
│   └── pom.xml                    # Maven 依赖配置
│
├── frontend/                        # Vue.js 前端项目
│   ├── src/
│   │   ├── views/                  # 页面组件（20+ 页面）
│   │   │   ├── Dashboard.vue              # 监测总览仪表盘
│   │   │   ├── WeatherExplore.vue         # 天气探索页面
│   │   │   ├── Earthquake.vue             # 地震监测页面
│   │   │   ├── Typhoon.vue                # 台风追踪页面
│   │   │   ├── Warnings.vue               # 气象预警页面
│   │   │   └── OpsMonitor.vue             # 运维监控页面
│   │   ├── components/             # 公共组件（10+ 组件）
│   │   │   ├── AIEarthPredict.vue         # AI 气象预测地球
│   │   │   ├── AirQualityCard.vue         # 空气质量卡片
│   │   │   ├── DualMap.vue                # 双地图组件
│   │   │   └── HourlyChart.vue            # 逐小时图表
│   │   ├── stores/                 # Pinia 状态管理（7个 store）
│   │   ├── api/                    # API 接口封装
│   │   ├── utils/                  # 工具函数
│   │   └── router/                 # 路由配置
│   ├── public/
│   │   ├── earth/                  # 3D 地球可视化资源
│   │   └── 天气图标/              # 天气图标（27个 GIF/PNG）
│   └── package.json                # npm 依赖配置
│
└── docker-compose.yml              # Docker 容器编排配置
```

## 🚀 快速开始

### 环境要求

| 环境 | 版本要求 |
|------|---------|
| Java | 21+ |
| Node.js | 18+ |
| MySQL | 8.0+ |
| Maven | 3.8+ |
| ZooKeeper | 3.8+ (用于 HBase) |
| Kafka | 3.6+ |
| HBase | 2.5+ |

### 1. 数据库配置

```sql
-- 创建 MySQL 数据库
CREATE DATABASE weather_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

### 2. 后端配置

编辑 `backend/src/main/resources/application.properties`：

```properties
# ============ MySQL ============
spring.datasource.url=jdbc:mysql://localhost:3306/weather_db?useUnicode=true&characterEncoding=utf-8&useSSL=false&serverTimezone=GMT%2B8
spring.datasource.username=YOUR_DB_USERNAME_HERE
spring.datasource.password=YOUR_DB_PASSWORD_HERE

# ============ JWT ============
jwt.secret=YOUR_JWT_SECRET_HERE

# ============ Email ============
spring.mail.host=YOUR_SMTP_HOST_HERE
spring.mail.username=YOUR_EMAIL_HERE
spring.mail.password=YOUR_EMAIL_PASSWORD_HERE

# ============ External APIs ============
qweather.key=YOUR_QWEATHER_API_KEY_HERE
baidu.ak=YOUR_BAIDU_MAP_AK_HERE
```

### 3. 启动后端

```bash
cd backend
mvn spring-boot:run
# 服务启动后: http://localhost:8080
```

### 4. 启动前端

```bash
cd frontend
npm install
npm run serve
# 前端启动后: http://localhost:8081
```

## 📋 API 端点文档

### 认证接口 (Auth)

| 接口 | 方法 | 说明 |
|------|------|------|
| `/api/auth/login` | POST | 用户登录 |
| `/api/auth/register` | POST | 用户注册 |
| `/api/auth/logout` | POST | 用户登出 |
| `/api/auth/send-code` | POST | 发送验证码 |
| `/api/auth/reset-password` | POST | 重置密码 |

### 天气接口 (Weather)

| 接口 | 方法 | 说明 |
|------|------|------|
| `/api/weather/realtime` | GET | 实时天气数据 |
| `/api/weather/forecast` | GET | 天气预报数据 |
| `/api/weather/hourly` | GET | 逐小时预报 |
| `/api/weather/air` | GET | 空气质量数据 |
| `/api/weather/marine` | GET | 海洋天气预报 |

### 灾害接口 (Disaster)

| 接口 | 方法 | 说明 |
|------|------|------|
| `/api/earthquake/list` | GET | 地震列表查询 |
| `/api/earthquake/realtime` | GET | 实时地震数据 |
| `/api/typhoon/list` | GET | 台风列表 |
| `/api/typhoon/path` | GET | 台风路径数据 |
| `/api/warnings/list` | GET | 气象预警列表 |

### 管理接口 (Admin)

| 接口 | 方法 | 说明 |
|------|------|------|
| `/api/alerts/list` | GET | 告警列表 |
| `/api/alerts/subscribe` | POST | 订阅预警 |
| `/api/regions/list` | GET | 区域列表 |
| `/api/statistics/summary` | GET | 统计数据 |
| `/api/flink/jobs` | GET | Flink 作业状态 |
| `/api/kafka/status` | GET | Kafka 状态 |

## 🐳 Docker 部署

项目提供了 docker-compose.yml 文件，可一键启动所有依赖服务：

```bash
# 启动所有服务（MySQL、Kafka、HBase）
docker-compose up -d

# 查看服务状态
docker-compose ps

# 查看日志
docker-compose logs -f

# 停止所有服务
docker-compose down
```

## 🔧 核心模块说明

### Flink 流处理管道

```
Kafka Topic ──▶ Flink ──▶ HBase
   (原始数据)    (实时处理)  (存储结果)
```

- **WeatherStreamJob**: 气象数据实时流处理，分钟级更新
- **DisasterStreamJob**: 灾害数据多源融合处理
- **规则引擎**: 自动评估灾害等级，触发预警

### WebSocket 实时推送

- 预警信息实时推送
- 地震事件即时通知
- 台风路径实时更新

## 📝 License

MIT License

## 🤝 贡献

欢迎提交 Issue 和 Pull Request！

---

**项目地址**: https://github.com/Killme666666/weather