<template>
  <div v-if="!item.hidden" class="sidebar-item">
    <template v-if="hasOneShowingChild(item.children, item) && (!onlyOneChild.children || onlyOneChild.noShowingChildren) && !item.alwaysShow">
      <el-menu-item v-if="onlyOneChild.meta" :index="resolvePath(onlyOneChild.path)" @click="handleClick(onlyOneChild, $event)">
        <el-icon v-if="onlyOneChild.meta.icon"><component :is="onlyOneChild.meta.icon" /></el-icon>
        <template #title>
          <span class="menu-title">{{ onlyOneChild.meta.title }}</span>
        </template>
      </el-menu-item>
    </template>

    <el-sub-menu v-else :index="resolvePath(item.path)">
      <template #title>
        <el-icon v-if="item.meta && item.meta.icon"><component :is="item.meta.icon" /></el-icon>
        <span class="menu-title">{{ item.meta && item.meta.title }}</span>
      </template>
      <sidebar-item
        v-for="child in item.children"
        :key="child.path"
        :item="child"
        :base-path="resolvePath(child.path)"
        class="nest-menu"
      />
    </el-sub-menu>
  </div>
</template>

<script>
import { useRouter } from 'vue-router'
import { isExternal } from '@/utils/validate'

export default {
  name: 'SidebarItem',
  props: {
    item: {
      type: Object,
      required: true
    },
    basePath: {
      type: String,
      default: ''
    }
  },
  setup() {
    return { router: useRouter() }
  },
  data() {
    return {
      onlyOneChild: null
    }
  },
  methods: {
    hasOneShowingChild(children = [], parent) {
      if (!children) {
        children = []
      }
      const showingChildren = children.filter(item => {
        if (item.hidden) {
          return false
        }
        this.onlyOneChild = item
        return true
      })
      if (showingChildren.length === 1) {
        return true
      }
      if (showingChildren.length === 0) {
        this.onlyOneChild = { ...parent, path: '', noShowingChildren: true }
        return true
      }
      return false
    },
    resolvePath(routePath) {
      if (isExternal(routePath)) {
        return routePath
      }
      if (isExternal(this.basePath)) {
        return this.basePath
      }
      if (routePath.startsWith('/')) {
        return routePath
      }
      const joined = (this.basePath || '') + '/' + (routePath || '')
      return joined.replace(/\/{2,}/g, '/').replace(/\/$/, '') || '/'
    },
    handleClick(child, event) {
      const link = child.meta && child.meta.link
      if (link) {
        event.preventDefault()
        window.open(link, '_blank')
        return
      }
      const target = this.resolvePath(child.path)
      if (this.$route.path !== target) {
        this.router.push(target).catch(() => {})
      }
    }
  }
}
</script>

<style scoped>
.menu-title {
  margin-left: 4px;
}
</style>