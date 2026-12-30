import { useRoute, useRouter } from 'vue-router'
import { useTagsViewStore } from '@/store/modules/tagsView'

export default function tab() {
  return {
    // 刷新当前 tab 页面
    refreshPage(obj) {
      const route = useRoute()
      const router = useRouter()
      if (obj === undefined) {
        route.matched.forEach((m) => {
          if (m.components && m.components.default && m.components.default.name) {
            if (!['Layout', 'ParentView'].includes(m.components.default.name)) {
              obj = { name: m.components.default.name, path: route.path, query: route.query }
            }
          }
        })
      }
      return useTagsViewStore().delCachedView(obj).then(() => {
        router.replace({
          path: '/redirect' + obj.path,
          query: obj.query
        })
      })
    },
    // 打开新的页面（可传 name 或 path）
    openPage(obj) {
      const router = useRouter()
      if (obj.name) {
        router.push({ name: obj.name, params: obj.params, query: obj.query })
      } else {
        router.push({ path: obj.path, query: obj.query })
      }
    },
    // 关闭当前页面
    closePage(obj) {
      const router = useRouter()
      if (obj === undefined) {
        router.go(-1)
      } else {
        router.push({ path: obj.path, query: obj.query })
      }
    },
    // 关闭所有页面打开新的页面
    closeAllPage(obj) {
      const router = useRouter()
      if (obj === undefined) {
        router.push({ path: '/index' })
      } else {
        router.push({ path: obj.path, query: obj.query })
      }
    },
    // 关闭左侧页面
    closeLeftPage(obj) {
      useTagsViewStore().delLeftTags(obj || useRoute())
    },
    // 关闭右侧页面
    closeRightPage(obj) {
      useTagsViewStore().delRightTags(obj || useRoute())
    },
    // 关闭其它页面
    closeOtherPage(obj) {
      useTagsViewStore().delOthersViews(obj || useRoute())
    },
    // 新窗口打开页面
    openTab(url) {
      window.open(url, '_blank')
    }
  }
}