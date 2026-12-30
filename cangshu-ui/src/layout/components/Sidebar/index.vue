<template>
  <div class="sidebar-container" :class="[sideTheme, { 'has-logo': showLogo }]">
    <logo v-if="showLogo" :collapse="isCollapse" />
    <el-scrollbar wrap-class="scrollbar-wrapper">
      <el-menu
        :default-active="activeMenu"
        :collapse="isCollapse"
        :background-color="menuBg"
        :text-color="menuText"
        :active-text-color="menuActiveText"
        :unique-opened="true"
        :collapse-transition="false"
        mode="vertical"
      >
        <sidebar-item
          v-for="(route, index) in sidebarRouters"
          :key="route.path + index"
          :item="route"
          :base-path="route.path"
        />
      </el-menu>
    </el-scrollbar>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { useAppStore } from '@/store/modules/app'
import { usePermissionStore } from '@/store/modules/permission'
import SidebarItem from './SidebarItem.vue'
import Logo from './Logo.vue'
import defaultSettings from '@/settings'

const appStore = useAppStore()
const permissionStore = usePermissionStore()
const route = useRoute()

const sideTheme = defaultSettings.sideTheme
const showLogo = defaultSettings.sidebarLogo
const isCollapse = computed(() => !appStore.sidebar.opened)
const sidebarRouters = computed(() => permissionStore.sidebarRouters)

const activeMenu = computed(() => {
  const { meta, path } = route
  if (meta && meta.activeMenu) {
    return meta.activeMenu
  }
  return path
})

const dark = { bg: '#304156', text: '#bfcbd9', active: '#409EFF' }
const light = { bg: '#ffffff', text: '#303133', active: '#409EFF' }
const theme = sideTheme === 'theme-dark' ? dark : light
const menuBg = computed(() => theme.bg)
const menuText = computed(() => theme.text)
const menuActiveText = computed(() => theme.active)
</script>

<style lang="scss" scoped>
.sidebar-container {
  background-color: var(--sidebar-bg);
}
</style>