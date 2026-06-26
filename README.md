# 气象监测平台 (Weather Monitoring Platform)

一个基于 Spring Boot + Vue.js 的综合气象监测平台，提供实时天气数据、台风预警、地震监测、空气质量分析等功能。

## ✨ 功能特性

### 🌤️ 核心功能
- **实时天气监控** - 获取全国各地区实时天气数据
- **台风路径追踪** - 实时追踪台风路径和强度变化
- **地震监测** - 对接 USGS 地震数据，实时展示全球地震信息
- **空气质量分析** - 展示 PM2.5、AQI 等空气质量指标
- **气象预警系统** - 自动推送暴雨、台风、寒潮等气象预警信息
- **历史数据查询** - 查询和对比历史气象数据

### 📊 数据可视化
- **交互式地图** - 基于百度地图的气象数据可视化
- **3D 地球视图** - 展示全球气象数据分布
- **趋势图表** - 使用 ECharts 展示气象趋势
- **数据报表** - 生成气象统计报表

### 🔐 系统管理
- **用户认证** - JWT 令牌认证系统
- **权限管理** - 超级管理员和普通管理员权限
- **邮件通知** - 预警信息邮件推送
- **WebSocket 实时推送** - 预警信息实时通知

## 🛠️ 技术栈

### 后端技术
| 技术 | 版本 | 说明 |
|------|------|------|
| Java | 21 | 编程语言 |
| Spring Boot | 3.2.x | 应用框架 |
| Spring Security | 6.2.x | 安全框架 |
| Spring Data JPA | 3.2.x | 数据访问 |
| MySQL | 8.0+ | 关系型数据库 |
| HBase | 2.5+ | 时序数据存储 |
| Apache Flink | 1.17+ | 流计算引擎 |
| Apache Kafka | 3.6+ | 消息队列 |
| WebSocket | - | 实时通信 |

### 前端技术
| 技术 | 版本 | 说明 |
|------|------|------|
| Vue.js | 3.x | 前端框架 |
| Pinia | 2.x | 状态管理 |
| Vue Router | 4.x | 路由管理 |
| ECharts | 5.x | 图表库 |
| Element Plus | 2.x | UI 组件库 |
| Baidu Maps API | - | 地图服务 |

### 外部 API
- **和风天气 API** - 天气数据来源
- **USGS Earthquake API** - 地震数据来源
- **百度地图 API** - 地理编码和地图服务

## 📁 项目结构

```
weather/
├── backend/                    # Spring Boot 后端
│   ├── src/main/java/un/com/backend/
│   │   ├── controller/         # REST API 控制层
│   │   ├── service/            # 业务逻辑层
│   │   ├── repository/         # 数据访问层
│   │   ├── entity/             # 数据库实体
│   │   ├── dto/                # 数据传输对象
│   │   ├── config/             # 配置类
│   │   ├── security/           # 安全相关
│   │   ├── flink/              # Flink 流处理
│   │   ├── websocket/          # WebSocket 通信
│   │   └── BackendApplication.java
│   ├── src/main/resources/
│   │   ├── application.properties  # 应用配置
│   │   └── static/             # 静态资源
│   └── pom.xml                 # Maven 配置
│
├── frontend/                   # Vue.js 前端
│   ├── src/
│   │   ├── views/              # 页面组件
│   │   ├── components/         # 通用组件
│   │   ├── stores/             # Pinia 状态管理
│   │   ├── api/                # API 接口
│   │   ├── utils/              # 工具函数
│   │   ├── router/             # 路由配置
│   │   ├── App.vue             # 根组件
│   │   └── main.js             # 入口文件
│   ├── public/                 # 静态资源
│   ├── package.json            # npm 配置
│   └── vue.config.js           # Vue 配置
│
└── docker-compose.yml          # Docker 编排配置
```

## 🚀 快速开始

### 环境要求

- **Java**: 21+
- **Node.js**: 18+
- **MySQL**: 8.0+
- **Maven**: 3.8+

### 后端启动

1. **配置数据库**
   ```bash
   # 创建 MySQL 数据库
   CREATE DATABASE weather_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   ```

2. **修改配置文件**
   ```bash
   # 编辑 backend/src/main/resources/application.properties
   # 修改数据库连接信息、API Key 等配置
   ```

3. **启动后端服务**
   ```bash
   cd backend
   mvn spring-boot:run
   ```

   服务启动后访问: http://localhost:8080

### 前端启动

1. **安装依赖**
   ```bash
   cd frontend
   npm install
   ```

2. **启动开发服务器**
   ```bash
   npm run serve
   ```

   前端启动后访问: http://localhost:8081

## 🔧 配置说明

### 后端配置 (application.properties)

需要配置以下关键参数：

```properties
# 数据库配置
spring.datasource.url=YOUR_DB_URL_HERE
spring.datasource.username=YOUR_DB_USERNAME_HERE
spring.datasource.password=YOUR_DB_PASSWORD_HERE

# JWT 配置
jwt.secret=YOUR_JWT_SECRET_HERE

# 邮件配置
spring.mail.host=YOUR_SMTP_HOST_HERE
spring.mail.username=YOUR_EMAIL_USERNAME_HERE
spring.mail.password=YOUR_EMAIL_PASSWORD_HERE

# 和风天气 API
qweather.key=YOUR_QWEATHER_API_KEY_HERE

# 百度地图 API
baidu.ak=YOUR_BAIDU_MAP_AK_HERE
```

### 前端配置

- 修改 `frontend/src/stores/map.js` 中的百度地图 AK
- 修改 `frontend/vue.config.js` 中的 API 地址

## 📋 API 文档

### 认证接口

| 接口 | 方法 | 说明 |
|------|------|------|
| `/api/auth/login` | POST | 用户登录 |
| `/api/auth/register` | POST | 用户注册 |
| `/api/auth/logout` | POST | 用户登出 |

### 天气接口

| 接口 | 方法 | 说明 |
|------|------|------|
| `/api/weather/realtime` | GET | 实时天气 |
| `/api/weather/forecast` | GET | 天气预报 |
| `/api/weather/air` | GET | 空气质量 |

### 预警接口

| 接口 | 方法 | 说明 |
|------|------|------|
| `/api/alerts/list` | GET | 获取预警列表 |
| `/api/alerts/subscribe` | POST | 订阅预警 |

## 📝 License

MIT License

## 🤝 贡献

欢迎提交 Issue 和 Pull Request！

---

**项目地址**: https://github.com/Killme666666/weather