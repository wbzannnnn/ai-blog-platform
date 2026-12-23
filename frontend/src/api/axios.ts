import axios from 'axios'
import { useAuthStore } from '@/stores/auth'

const instance = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 120000
})

instance.interceptors.request.use(
  (config) => {
    const authStore = useAuthStore()
    if (authStore.token) {
      config.headers.Authorization = `Bearer ${authStore.token}`
    }
    return config
  },
  (error) => {
    return Promise.reject(error)
  }
)

instance.interceptors.response.use(
  (response) => {
    return response.data
  },
  (error) => {
    const sentToken = error.config?.headers?.Authorization
    const isLoginRequest = error.config?.url === '/auth/login'
    if (error.response?.status === 401 && !isLoginRequest && sentToken === 'Bearer ' + useAuthStore().token) {
      useAuthStore().logout()
      window.location.replace('/login?redirect=' + encodeURIComponent(location.pathname + location.search))
    }
    return Promise.reject(error)
  }
)

export default instance

