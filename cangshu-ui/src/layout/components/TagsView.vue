<template>
  <div class="tags-view-container">
    <el-scrollbar class="tags-view-wrapper" wrap-class="tags-scrollbar-wrapper" :horizontal="true" ref="scrollRef">
      <router-link
        v-for="tag in visitedViews"
        :key="tag.path"
        :to="{ path: tag.path, query: tag.query }"
        class="tags-view-item"
        :class="{ active: isActive(tag) }"
        @contextmenu.prevent="openMenu(tag, $event)"
      >
        <span>{{ tag.title }}</span>
        <el-icon v-if="!tag.meta.affix" class="close-icon" @click.prevent.stop="closeSelectedTag(tag)"><Close /></el-icon>
      </router-link>
    </el-scrollbar>
    <ul v-show="visible" :style="{ left: left + 'px', top: top + 'px' }" class="contextmenu">
      <li @click="refreshSelectedTag(selectedTag)">刷新页面</li>
      <li v-if="!(selectedTag.meta && selectedTag.meta.affix)" @click="closeSelectedTag(selectedTag)">关闭当前</li>
      <li @click="closeOthersTags">关闭其他</li>
      <li @click="closeAllTags(selectedTag)">关闭所有</li>
    </ul>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Close } from '@element-plus/icons-vue'
import { useTagsViewStore } from '@/store/modules/tagsView'
import { usePermissionStore } from '@/store/modules/permission'

const route = useRoute()
const router = useRouter()
const tagsViewStore = useTagsViewStore()
const permissionStore = usePermissionStore()

const scrollRef = ref(null)
const visible = ref(false)
const top = ref(0)
const left = ref(0)
const selectedTag = ref({})

const visitedViews = computed(() => tagsViewStore.visitedViews)

watch(() => route.path, () => {
  addTags()
})

watch(visible, (value) => {
  if (value) {
    document.body.addEventListener('click', closeMenu)
  } else {
    document.body.removeEventListener('click', closeMenu)
  }
})

onMounted(() => {
  initTags()
  addTags()
})

function isActive(tag) {
  return tag.path === route.path
}

function addTags() {
  if (route.name) {
    tagsViewStore.addView(route)
  }
}

function initTags() {
  const res = filterAffixTags(router.getRoutes ? permissionStore.routes : [])
  for (const tag of res) {
    if (tag.name) {
      tagsViewStore.addVisitedView(tag)
    }
  }
}

function filterAffixTags(routes, basePath = '') {
  let tags = []
  routes.forEach(routeItem => {
    const rawPath = routeItem.path && routeItem.path.startsWith('/') ? routeItem.path : basePath + '/' + routeItem.path
    // 归一化斜杠：首页父路由 path 为空串，直接拼接会得到 //index，需折叠多余斜杠与实际路由 /index 对齐
    const routePath = rawPath.replace(/\/{2,}/g, '/') || '/'
    if (routeItem.meta && routeItem.meta.affix) {
      tags.push({
        fullPath: routePath,
        path: routePath,
        name: routeItem.name,
        title: routeItem.meta.title,
        meta: { ...routeItem.meta }
      })
    }
    if (routeItem.children) {
      const tempTags = filterAffixTags(routeItem.children, routePath)
      if (tempTags.length >= 1) {
        tags = [...tags, ...tempTags]
      }
    }
  })
  return tags
}

function closeSelectedTag(view) {
  tagsViewStore.delView(view).then(({ visitedViews }) => {
    if (isActive(view)) {
      toLastView(visitedViews, view)
    }
  })
}

function refreshSelectedTag(view) {
  tagsViewStore.delCachedView(view).then(() => {
    const { path, query } = view
    nextTick(() => {
      router.replace({ path: '/redirect' + path, query })
    })
  })
}

function closeOthersTags() {
  if (selectedTag.value.fullPath !== route.fullPath && selectedTag.value.path !== route.path) {
    router.push(selectedTag.value.fullPath || selectedTag.value.path)
    return
  }
  tagsViewStore.delOthersViews(selectedTag.value)
  closeMenu()
}

function closeAllTags(view) {
  tagsViewStore.delAllViews()
  if (visitedViews.value.some(v => v.path === view.path)) {
    return
  }
  tagsViewStore.addVisitedView(view)
  toLastView(visitedViews.value, view)
  closeMenu()
}

function toLastView(visitedViews, view) {
  const latestView = visitedViews.slice(-1)[0]
  if (latestView) {
    router.push(latestView.fullPath || latestView.path)
  } else {
    if (view.name === 'Index') {
      router.replace({ path: '/redirect' + view.fullPath })
    } else {
      router.push('/')
    }
  }
}

function openMenu(tag, e) {
  const menuMinWidth = 105
  const offsetLeft = e.currentTarget.getBoundingClientRect().left
  const offsetWidth = e.currentTarget.offsetWidth
  const maxLeft = offsetWidth - menuMinWidth
  const l = e.clientX - offsetLeft

  left.value = l > maxLeft ? maxLeft : l
  top.value = e.currentTarget.getBoundingClientRect().top + 20
  visible.value = true
  selectedTag.value = tag
}

function closeMenu() {
  visible.value = false
}
</script>

<style lang="scss" scoped>
.tags-view-container {
  height: 34px;
  width: 100%;
  background: #fff;
  border-bottom: 1px solid #d8dce5;
  box-shadow: 0 1px 3px 0 rgba(0, 0, 0, 0.12), 0 0 3px 0 rgba(0, 0, 0, 0.04);

  .tags-view-wrapper {
    white-space: nowrap;
    padding: 0 5px;
    height: 34px;

    .tags-view-item {
      display: inline-flex;
      align-items: center;
      position: relative;
      cursor: pointer;
      height: 26px;
      line-height: 26px;
      border: 1px solid #d8dce5;
      color: #495060;
      background: #fff;
      padding: 0 8px;
      font-size: 12px;
      margin-left: 5px;
      margin-top: 4px;
      border-radius: 3px;
      text-decoration: none;

      &.active {
        background-color: #409eff;
        color: #fff;
        border-color: #409eff;

        &::before {
          content: '';
          background: #fff;
          display: inline-block;
          width: 8px;
          height: 8px;
          border-radius: 50%;
          position: relative;
          margin-right: 4px;
        }
      }

      .close-icon {
        font-size: 12px;
        margin-left: 4px;
        border-radius: 50%;

        &:hover {
          background-color: #b4bccc;
          color: #fff;
        }
      }
    }
  }

  .contextmenu {
    margin: 0;
    background: #fff;
    z-index: 3000;
    position: fixed;
    list-style-type: none;
    padding: 5px 0;
    border-radius: 4px;
    font-size: 12px;
    font-weight: 400;
    color: #333;
    box-shadow: 2px 2px 3px 0 rgba(0, 0, 0, 0.3);

    li {
      margin: 0;
      padding: 7px 16px;
      cursor: pointer;

      &:hover {
        background: #eee;
      }
    }
  }
}
</style>