import { defineStore } from 'pinia'
import { getRouters } from '@/api/menu'
import router, { constantRoutes } from '@/router'
import Layout from '@/layout/index.vue'
import ParentView from '@/components/ParentView/index.vue'

const modules = import.meta.glob('./../../views/**/*.vue')

/**
 * 动态加载视图组件
 */
function loadView(view) {
  if (!view) {
    return () => import('@/views/error/404.vue')
  }
  // 兼容后端 component 既可能返回 "system/user" 也可能返回 "system/user/index"；
  // 且不依赖 import.meta.glob 返回键的具体前缀形式（./../../ 或 /src 等），统一按后缀匹配。
  const target = String(view).replace(/^\/+/, '').replace(/\.vue$/, '')
  const wanted = [`${target}.vue`, `${target}/index.vue`]
  const hit = Object.keys(modules).find(key =>
    wanted.some(w => key === w || key.endsWith('/' + w))
  )
  return hit ? modules[hit] : (() => import('@/views/error/404.vue'))
}

/**
 * 将 /getRouters 返回的 SysMenu 树转换为 vue-router 路由结构
 *
 * @param menus 当前层级的菜单节点
 * @param isTop 是否处于路由表顶层。必须按递归层级判定，不能用 parentId === 0 推断：
 *              角色只授权子菜单时，后端 TreeUtils 会把这类孤儿节点提升为根，
 *              但其 parentId 仍指向未授权的父菜单，旧逻辑会给顶层路由生成不带前导 '/' 的
 *              相对路径，router.addRoute 直接抛错并被登录守卫当作登录失败处理。
 */
function convertMenus(menus, isTop = true) {
  const res = []
  for (const menu of menus) {
    if (!menu || menu.menuType === 'F') {
      continue
    }
    const isDir = menu.menuType === 'M'
    const external = menu.isFrame === '0'
    const route = {
      name: menu.routeName || toRouteName(menu.path),
      path: isTop ? '/' + normalizePath(menu.path) : normalizePath(menu.path),
      hidden: menu.visible === '1',
      meta: {
        title: menu.menuName,
        icon: menu.icon || '',
        noCache: menu.isCache === '1',
        link: external ? menu.path : null
      }
    }
    if (menu.query) {
      try {
        route.query = typeof menu.query === 'string' ? JSON.parse(menu.query) : menu.query
      } catch (e) {
        route.query = undefined
      }
    }
    if (isDir) {
      route.component = isTop ? Layout : ParentView
      route.alwaysShow = true
      route.redirect = 'noRedirect'
    } else if (external) {
      // 外链菜单：侧边栏点击直接新窗口打开，这里生成占位路由
      route._external = true
      route.meta.link = menu.path
      route.path = '/external-' + (menu.routeName || toRouteName(menu.path) || 'link')
      route.component = isTop ? Layout : ParentView
      route.children = []
    } else {
      route.component = loadView(menu.component)
    }
    if (menu.children && menu.children.length > 0) {
      const children = convertMenus(menu.children, false)
      if (children.length > 0) {
        route.children = children
        if (isDir && !route.redirect) {
          route.redirect = children[0].path
        }
      }
    }
    res.push(route)
  }
  return res
}

function normalizePath(path) {
  if (!path) {
    return ''
  }
  return path.startsWith('/') ? path.substring(1) : path
}

function toRouteName(path) {
  if (!path) {
    return undefined
  }
  const name = normalizePath(path)
  return name.charAt(0).toUpperCase() + name.slice(1)
}

export const usePermissionStore = defineStore('permission', {
  state: () => ({
    routes: [],
    addRoutes: [],
    defaultRoutes: [],
    topbarRouters: [],
    sidebarRouters: []
  }),
  actions: {
    generateRoutes() {
      return new Promise((resolve, reject) => {
        getRouters().then(res => {
          const data = JSON.parse(JSON.stringify(res.data || []))
          const accessRoutes = convertMenus(data)
          this.addRoutes = accessRoutes
          this.routes = constantRoutes.concat(accessRoutes)
          this.sidebarRouters = constantRoutes.concat(accessRoutes)
          this.defaultRoutes = constantRoutes.concat(accessRoutes)
          this.topbarRouters = constantRoutes.concat(accessRoutes)
          resolve(accessRoutes)
        }).catch(error => {
          reject(error)
        })
      })
    },
    /**
     * 重置路由：移除上一个用户注册的动态业务路由并清空菜单状态。
     * 路由守卫只会 addRoute、从不 removeRoute，切换用户后旧用户的路由仍残留在单例 router 上，
     * 新用户可通过 URL 直达这些越权页面（组件加载后接口返回无权限/500）。登出时调用本方法清理。
     */
    resetRoutes() {
      ;(this.addRoutes || []).forEach((r) => {
        if (r && r.name && router.hasRoute(r.name)) {
          router.removeRoute(r.name)
        }
      })
      this.routes = []
      this.addRoutes = []
      this.defaultRoutes = []
      this.topbarRouters = []
      this.sidebarRouters = []
    }
  }
})