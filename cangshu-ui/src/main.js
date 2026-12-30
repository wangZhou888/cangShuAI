import { createApp } from 'vue'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'
import zhCn from 'element-plus/es/locale/lang/zh-cn'

import App from './App.vue'
import router from './router'
import store from './store'
import plugins from './plugins'
import directives from './directives'

import Pagination from '@/components/Pagination/index.vue'
import RightToolbar from '@/components/RightToolbar/index.vue'
import DictTag from '@/components/DictTag/index.vue'

import '@/assets/styles/index.scss'
import '@/permission'

const app = createApp(App)

// 全局注册 Element Plus 图标（菜单 icon 以组件名动态渲染）
for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(key, component)
}

// 全局组件
app.component('Pagination', Pagination)
app.component('RightToolbar', RightToolbar)
app.component('DictTag', DictTag)

app.use(store)
app.use(router)
app.use(ElementPlus, { locale: zhCn })
app.use(plugins)
app.use(directives)

app.mount('#app')