<template>
  <el-popover trigger="click" :width="420" placement="bottom-start">
    <template v-slot:reference>
      <el-input v-model="iconName" placeholder="点击选择图标" readonly clearable @clear="handleClear">
        <template v-slot:prefix>
          <el-icon v-if="iconName"><component :is="iconName" /></el-icon>
        </template>
      </el-input>
    </template>
    <div class="icon-select-cols">
      <el-input v-model="search" placeholder="搜索图标" clearable size="small" class="mb8" />
      <el-scrollbar height="260px">
        <ul class="icon-grid">
          <li v-for="name in filteredIcons" :key="name" :class="{ active: name === iconName }" @click="handleSelect(name)">
            <el-icon :size="18"><component :is="name" /></el-icon>
            <span class="icon-label">{{ name }}</span>
          </li>
        </ul>
      </el-scrollbar>
    </div>
  </el-popover>
</template>

<script>
import * as ElementPlusIcons from '@element-plus/icons-vue'

export default {
  name: 'IconSelect',
  props: {
    modelValue: {
      type: String,
      default: ''
    }
  },
  emits: ['update:modelValue'],
  data() {
    return {
      search: '',
      icons: Object.keys(ElementPlusIcons)
    }
  },
  computed: {
    iconName: {
      get() {
        return this.modelValue
      },
      set(value) {
        this.$emit('update:modelValue', value)
      }
    },
    filteredIcons() {
      const keyword = this.search.trim().toLowerCase()
      if (!keyword) {
        return this.icons
      }
      return this.icons.filter(name => name.toLowerCase().includes(keyword))
    }
  },
  methods: {
    handleSelect(name) {
      this.$emit('update:modelValue', name)
    },
    handleClear() {
      this.$emit('update:modelValue', '')
    }
  }
}
</script>

<style scoped>
.icon-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 4px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.icon-grid li {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  padding: 8px 4px;
  cursor: pointer;
  border-radius: 4px;
  color: #606266;
}

.icon-grid li:hover {
  color: #409eff;
  background-color: #ecf5ff;
}

.icon-grid li.active {
  color: #fff;
  background-color: #409eff;
}

.icon-label {
  max-width: 100%;
  overflow: hidden;
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>