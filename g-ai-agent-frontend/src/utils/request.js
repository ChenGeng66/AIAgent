import axios from 'axios'

// Axios 通用请求封装
const request = axios.create({
  // 通过 vite 代理转发到后端 http://localhost:8123
  baseURL: '/api',
  timeout: 15000
})

// 请求拦截器
request.interceptors.request.use(
  (config) => {
    return config
  },
  (error) => Promise.reject(error)
)

// 响应拦截器
request.interceptors.response.use(
  (response) => response.data,
  (error) => Promise.reject(error)
)

export default request
