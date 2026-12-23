import { createApp } from 'vue'
import { createPinia } from 'pinia'
import {
  ElAlert, ElAvatar, ElButton, ElCard, ElDialog, ElDrawer, ElDropdown, ElDropdownItem,
  ElDropdownMenu, ElEmpty, ElForm, ElFormItem, ElIcon, ElInput, ElLoading, ElOption,
  ElPagination, ElPopover, ElSelect, ElSkeleton, ElSwitch, ElTable, ElTableColumn,
  ElTag, ElTooltip
} from 'element-plus'
import 'element-plus/dist/index.css'
import App from './App.vue'
import router from './router'
import './styles/tokens.css'

const app = createApp(App)

app.use(createPinia())
for (const component of [
  ElAlert, ElAvatar, ElButton, ElCard, ElDialog, ElDrawer, ElDropdown, ElDropdownItem,
  ElDropdownMenu, ElEmpty, ElForm, ElFormItem, ElIcon, ElInput, ElLoading, ElOption,
  ElPagination, ElPopover, ElSelect, ElSkeleton, ElSwitch, ElTable, ElTableColumn,
  ElTag, ElTooltip
]) app.use(component)
app.use(router)

app.mount('#app')
