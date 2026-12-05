import axios from "axios";

const API = import.meta.env.VITE_API_BASE || ''

export const api = axios.create({ baseURL: API })

api.interceptors.request.use((config) => {
    const jwt = localStorage.getItem('jwt')
    if(jwt) config.headers.Authorization = `Bearer ${jwt}`
    return config
})

api.interceptors.response.use(
  (r) => r,
  (err) => {
    const status = err.response?.status
    if (status === 401) {
      localStorage.removeItem('jwt')
      localStorage.removeItem('user')
      if (window.location.pathname !== '/login') window.location.href = '/login'
    }
    return Promise.reject(err)
  }
)
