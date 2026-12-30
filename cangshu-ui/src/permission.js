import router from './router'
import { dynamicRoutes } from './router'
import NProgress from 'nprogress'
import 'nprogress/nprogress.css'
import { ElMessage } from 'element-plus'
import { getToken } from '@/utils/auth'
import { isRelogin } from '@/utils/request'
import { useUserStore } from '@/store/modules/user'
import { usePermissionStore } from '@/store/modules/permission'
import defaultSettings from '@/settings'

NProgress.configure({ showSpinner: false })

const whiteList = ['/login', '/register']

router.beforeEach((to, from, next) => {
  NProgress.start()
  document.title = getPageTitle(to.meta && to.meta.title)
  if (getToken()) {
    if (to.path === '/login') {
      next({ path: '/' })
      NProgress.done()
    } else {
      const userStore = useUserStore()
      if (userStore.roles.length === 0) {
        // 初始路由解析阶段抑制拦截器的过期弹窗，改由守卫统一跳转，
        // 避免刷新时登录页叠加“会话已过期”对话框且按钮卡住不跳转。
        isRelogin.show = true
        const permissionStore = usePermissionStore()
        userStore.getInfo().then(() => {
          return permissionStore.generateRoutes()
        }).then(accessRoutes => {
          accessRoutes.forEach(route => {
            router.addRoute(route)
          })
          // 兜底路由必须最后注册，否则会遮蔽上面新加的动态路由
          dynamicRoutes.forEach(route => {
            router.addRoute(route)
          })
          isRelogin.show = false
          next({ ...to, replace: true })
        }).catch(err => {
          isRelogin.show = false
          userStore.logOut().then(() => {
            ElMessage.error(err || '获取用户信息失败')
            next({ path: '/' })
          })
        })
      } else {
        next()
      }
    }
  } else {
    if (whiteList.includes(to.path)) {
      next()
    } else {
      next(`/login?redirect=${encodeURIComponent(to.fullPath)}`)
      NProgress.done()
    }
  }
})

router.afterEach(() => {
  NProgress.done()
})

function getPageTitle(pageTitle) {
  const title = defaultSettings.title || '仓鼠 AI 管理系统'
  if (pageTitle && defaultSettings.dynamicTitle) {
    return `${pageTitle} - ${title}`
  }
  return title
}