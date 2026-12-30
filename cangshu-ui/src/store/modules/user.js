import { defineStore } from 'pinia'
import { login as loginApi, logout as logoutApi, getInfo as getInfoApi } from '@/api/login'
import { getToken, setToken, removeToken } from '@/utils/auth'
import defaultAvatar from '@/assets/images/profile.svg'

export const useUserStore = defineStore('user', {
  state: () => ({
    token: getToken(),
    id: null,
    name: '',
    nickName: '',
    avatar: '',
    roles: [],
    permissions: []
  }),
  actions: {
    // 登录
    login(userInfo) {
      const { username, password, code, uuid } = userInfo
      return new Promise((resolve, reject) => {
        loginApi(username.trim(), password, code, uuid).then(res => {
          const token = res.data && res.data.token
          setToken(token)
          this.token = token
          resolve()
        }).catch(error => {
          reject(error)
        })
      })
    },
    // 获取用户信息
    getInfo() {
      return new Promise((resolve, reject) => {
        getInfoApi().then(res => {
          const data = res.data
          if (data.roles && data.roles.length > 0) {
            this.roles = data.roles
          } else {
            this.roles = ['ROLE_DEFAULT']
          }
          this.id = data.user.userId
          this.name = data.user.userName
          this.nickName = data.user.nickName
          this.avatar = data.user.avatar || defaultAvatar
          this.permissions = data.permissions || []
          resolve(res)
        }).catch(error => {
          reject(error)
        })
      })
    },
    // 退出登录
    logOut() {
      return new Promise((resolve) => {
        // 无论后端登出接口成功与否，都必须清理本地 token 与状态：
        // 令牌过期场景下登出接口可能失败，若仅在成功分支清理，会导致
        // 路由守卫拿不到 resolve 而卡住（next 不执行），页面刷新后无法跳转登录页。
        const clearLocal = () => {
          this.token = ''
          this.roles = []
          this.permissions = []
          this.name = ''
          this.nickName = ''
          this.avatar = ''
          removeToken()
          // 清理上一个用户的前端残留状态，防止切换用户串数据/越权直达：
          // 1) tagsView 页签（含 keep-alive 缓存名）；2) permission 动态路由。
          // 采用动态 import 规避 store 间循环依赖。
          Promise.all([
            import('@/store/modules/tagsView'),
            import('@/store/modules/permission')
          ]).then(([{ useTagsViewStore }, { usePermissionStore }]) => {
            useTagsViewStore().delAllViews()
            usePermissionStore().resetRoutes()
          }).catch(() => {})
          resolve()
        }
        logoutApi().then(clearLocal).catch(clearLocal)
      })
    }
  }
})