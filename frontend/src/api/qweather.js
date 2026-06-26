import axios from 'axios'

const api = axios.create({
    baseURL: '/api/v1/weather',
    timeout: 10000
})

// 请求拦截器
api.interceptors.request.use(
    config => {
        const token = localStorage.getItem('token')
        if (token) {
            config.headers.Authorization = 'Bearer ' + token
        }
        return config
    },
    error => Promise.reject(error)
)

// ==================== Geo ====================

/**
 * 城市搜索
 * @param {string} location - 城市名/经纬度/LocationID
 * @param {object} params - 可选参数 { adm, range, number, lang }
 */
export const cityLookup = (location, params = {}) => {
    return api.get('/geo/city', { params: { location, ...params } })
}

/**
 * 热门城市
 * @param {object} params - { range, number }
 */
export const topCities = (params = {}) => {
    return api.get('/geo/top', { params })
}

/**
 * POI 搜索
 * @param {string} location
 * @param {string} type - scenic 或 TSTA
 * @param {object} params - { city, number }
 */
export const poiLookup = (location, type, params = {}) => {
    return api.get('/geo/poi', { params: { location, type, ...params } })
}

// ==================== 天气 ====================

/**
 * 实时天气
 * @param {string} location - 城市名/经纬度
 */
export const weatherNow = (location) => {
    return api.get('/now', { params: { location } })
}

/**
 * 每日天气预报
 * @param {string} location
 * @param {string} days - 3d/7d/10d/15d/30d
 */
export const weatherDaily = (location, days = '7d') => {
    return api.get('/daily', { params: { location, days } })
}

/**
 * 逐小时天气预报
 * @param {string} location
 * @param {string} hours - 24h/72h/168h
 */
export const weatherHourly = (location, hours = '24h') => {
    return api.get('/hourly', { params: { location, hours } })
}

/**
 * 格点实时天气
 * @param {string} location - 经纬度
 */
export const gridWeatherNow = (location) => {
    return api.get('/grid/now', { params: { location } })
}

/**
 * 格点每日天气预报
 * @param {string} location
 * @param {string} days - 3d/7d
 */
export const gridWeatherDaily = (location, days = '3d') => {
    return api.get('/grid/daily', { params: { location, days } })
}

/**
 * 格点逐小时天气预报
 * @param {string} location
 * @param {string} hours - 24h/72h
 */
export const gridWeatherHourly = (location, hours = '24h') => {
    return api.get('/grid/hourly', { params: { location, hours } })
}

/**
 * 分钟级降水
 * @param {string} location - 经纬度
 */
export const minutelyPrecip = (location) => {
    return api.get('/minutely', { params: { location } })
}

/**
 * 天气预警
 * @param {number} lat
 * @param {number} lng
 */
export const weatherAlert = (lat, lng) => {
    return api.get('/alert', { params: { lat, lng } })
}

/**
 * 天气指数预报
 * @param {string} location
 * @param {string} days - 1d/3d
 * @param {string} type - 指数类型，多个用逗号分隔
 */
export const weatherIndices = (location, days = '1d', type = '') => {
    return api.get('/indices', { params: { location, days, type } })
}

// ==================== 空气质量 ====================

/**
 * 实时空气质量
 * @param {number} lat
 * @param {number} lng
 */
export const airCurrent = (lat, lng) => {
    return api.get('/aqi/current', { params: { lat, lng } })
}

/**
 * 空气质量小时预报
 * @param {number} lat
 * @param {number} lng
 */
export const airHourly = (lat, lng) => {
    return api.get('/aqi/hourly', { params: { lat, lng } })
}

/**
 * 空气质量每日预报
 * @param {number} lat
 * @param {number} lng
 */
export const airDaily = (lat, lng) => {
    return api.get('/aqi/daily', { params: { lat, lng } })
}

/**
 * 监测站数据
 * @param {string} locationId
 */
export const airStation = (locationId) => {
    return api.get('/aqi/station', { params: { locationId } })
}

// ==================== 历史数据 ====================

/**
 * 天气时光机
 * @param {string} location - LocationID
 * @param {string} date - 日期 YYYYMMDD
 */
export const historicalWeather = (location, date) => {
    return api.get('/historical/weather', { params: { location, date } })
}

/**
 * 空气质量时光机
 * @param {string} location - LocationID
 * @param {string} date - 日期 YYYYMMDD
 */
export const historicalAir = (location, date) => {
    return api.get('/historical/air', { params: { location, date } })
}

// ==================== 台风数据 ====================

/**
 * 台风列表
 * @param {object} params - { basin, year }
 */
export const stormList = (params = {}) => {
    return api.get('/tropical/storm-list', { params })
}

/**
 * 台风预报
 * @param {string} stormId
 */
export const stormForecast = (stormId) => {
    return api.get('/tropical/storm-forecast', { params: { stormid: stormId } })
}

/**
 * 台风实况和路径
 * @param {string} stormId
 */
export const stormTrack = (stormId) => {
    return api.get('/tropical/storm-track', { params: { stormid: stormId } })
}

// ==================== 天文数据 ====================

/**
 * 日出日落
 * @param {string} location
 * @param {string} date - 日期 YYYYMMDD
 */
export const sun = (location, date) => {
    return api.get('/astronomy/sun', { params: { location, date } })
}

/**
 * 月升月落和月相
 * @param {string} location
 * @param {string} date - 日期 YYYYMMDD
 */
export const moon = (location, date) => {
    return api.get('/astronomy/moon', { params: { location, date } })
}

/**
 * 太阳高度角
 * @param {string} location - 经纬度
 * @param {string} date - YYYYMMDD
 * @param {string} time - HHmm
 * @param {object} params - { tz, alt }
 */
export const solarElevation = (location, date, time, params = {}) => {
    return api.get('/astronomy/solar-elevation', { params: { location, date, time, ...params } })
}

// ==================== 兼容别名（供 Dashboard 等模块使用） ====================

/** 实时天气 (realtimeWeather = weatherNow) */
export const realtimeWeather = (location) => weatherNow(location)

/** 逐小时预报 (hourlyForecast = weatherHourly) */
export const hourlyForecast = (location, hours = '24h') => weatherHourly(location, hours)

/** 实时空气质量 (realtimeAir = airCurrent, 接受 location 字符串如 '116.41,39.92') */
export const realtimeAir = async (location) => {
    const parts = location.split(',')
    if (parts.length === 2) {
        return airCurrent(parseFloat(parts[1]), parseFloat(parts[0]))
    }
    return airCurrent(parseFloat(location), parseFloat(location))
}

export default {
    cityLookup,
    topCities,
    poiLookup,
    weatherNow,
    weatherDaily,
    weatherHourly,
    gridWeatherNow,
    gridWeatherDaily,
    gridWeatherHourly,
    minutelyPrecip,
    weatherAlert,
    weatherIndices,
    airCurrent,
    airHourly,
    airDaily,
    airStation,
    historicalWeather,
    historicalAir,
    stormList,
    stormForecast,
    stormTrack,
    sun,
    moon,
    solarElevation
}
