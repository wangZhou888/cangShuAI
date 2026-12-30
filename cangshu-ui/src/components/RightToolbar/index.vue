<template>
  <div class="top-right-btn" :style="{ lineHeight: '32px' }">
    <el-row>
      <el-tooltip class="item" effect="dark" :content="showSearch ? '隐藏搜索' : '显示搜索'" placement="top">
        <el-button circle :icon="Search" @click="toggleSearch()" />
      </el-tooltip>
      <el-tooltip class="item" effect="dark" content="刷新" placement="top">
        <el-button circle :icon="Refresh" @click="refresh()" />
      </el-tooltip>
      <el-popover
        v-if="columns && columns.length"
        :visible="visible"
        :width="200"
        placement="bottom"
        trigger="click"
        @show="showPopover"
        @hide="hidePopover"
      >
        <template #reference>
          <el-tooltip class="item" effect="dark" content="显隐列" placement="top">
            <el-button circle :icon="Operation" @click="showColumn()" />
          </el-tooltip>
        </template>
        <el-checkbox v-model="checkAll" :indeterminate="isIndeterminate" @change="handleCheckAllChange">全选</el-checkbox>
        <div style="margin: 5px 0" />
        <el-checkbox-group v-model="checkedColumns" @change="handleCheckedChange">
          <el-checkbox v-for="item in columns" :key="item.key" :value="item.key">{{ item.label }}</el-checkbox>
        </el-checkbox-group>
      </el-popover>
    </el-row>
  </div>
</template>

<script setup>
import { ref, watch } from 'vue'
import { Search, Refresh, Operation } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'

const props = defineProps({
  showSearch: {
    type: Boolean,
    default: true
  },
  columns: {
    type: Array,
    default: null
  }
})

const emit = defineEmits(['update:showSearch', 'queryTable', 'update:columns'])

const visible = ref(false)
const checkAll = ref(true)
const isIndeterminate = ref(false)
const checkedColumns = ref((props.columns || []).filter(col => col.visible).map(col => col.key))

watch(() => props.columns, (val) => {
  checkedColumns.value = (val || []).filter(col => col.visible).map(col => col.key)
  updateIndeterminate()
})

function toggleSearch() {
  emit('update:showSearch', !props.showSearch)
}

function refresh() {
  emit('queryTable')
}

function showColumn() {
  visible.value = !visible.value
}

function showPopover() {
  updateIndeterminate()
}

function hidePopover() {
  visible.value = false
}

function updateIndeterminate() {
  const total = (props.columns || []).length
  const checked = checkedColumns.value.length
  isIndeterminate.value = checked > 0 && checked < total
  checkAll.value = total > 0 && checked === total
}

function handleCheckAllChange(val) {
  checkedColumns.value = val ? (props.columns || []).map(col => col.key) : []
  isIndeterminate.value = false
  handleCheckedChange()
}

function handleCheckedChange() {
  updateIndeterminate()
  if (!props.columns) {
    return
  }
  if (checkedColumns.value.length === 0) {
    ElMessage.warning('请至少选择一个列')
    checkedColumns.value = props.columns.filter(col => col.visible).map(col => col.key)
    updateIndeterminate()
    return
  }
  const newColumns = props.columns.map(col => {
    return { ...col, visible: checkedColumns.value.includes(col.key) }
  })
  emit('update:columns', newColumns)
}
</script>

<style lang="scss" scoped>
:deep(.el-transfer-panel) {
  height: 290px;
  width: 300px;
}

.top-right-btn {
  position: relative;
  float: right;
  display: flex;
  align-items: center;

  :deep(.el-button) {
    margin-left: 10px;
  }

  :deep(.el-button:first-child) {
    margin-left: 0;
  }
}
</style>