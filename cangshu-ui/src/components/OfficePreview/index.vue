<template>
  <el-dialog
    v-model="visible"
    :title="file.name || '文档预览'"
    width="80%"
    top="5vh"
    append-to-body
    class="office-preview-dialog"
    @closed="emit('close')"
  >
    <div v-loading="loading" class="office-preview-body">
      <el-empty v-if="error" :description="error">
        <el-button type="primary" tag="a" :href="file.url" target="_blank" rel="noopener noreferrer">下载文件</el-button>
      </el-empty>
      <VueOfficeDocx v-else-if="kind === 'docx' && buffer" :src="buffer" @rendered="loading = false" @error="onError" />
      <VueOfficeExcel v-else-if="kind === 'xlsx' && buffer" :src="buffer" @rendered="loading = false" @error="onError" />
    </div>
  </el-dialog>
</template>

<script setup name="OfficePreview">
import { ref, computed, onMounted } from 'vue'
import VueOfficeDocx from '@vue-office/docx'
import VueOfficeExcel from '@vue-office/excel'
import '@vue-office/docx/lib/index.css'
import '@vue-office/excel/lib/index.css'
import request from '@/utils/request'

// file: { url 绝对地址, name 弹窗标题 }
const props = defineProps({
  file: { type: Object, required: true }
})
const emit = defineEmits(['close'])

const visible = ref(true)
const loading = ref(true)
const error = ref('')
const buffer = ref(null)
const kind = computed(() => {
  const path = String(props.file.url || '').split(/[?#]/)[0]
  return path.slice(path.lastIndexOf('.') + 1).toLowerCase()
})

function onError(e) {
  loading.value = false
  error.value = '文档解析失败：' + (e && e.message ? e.message : '文件可能已损坏或格式不受支持')
}

// 自己取二进制再交给渲染组件，读取失败（文件被清理/无权限）能给出可读提示和下载兜底
onMounted(async () => {
  try {
    buffer.value = await request({ url: props.file.url, method: 'get', responseType: 'arraybuffer' })
  } catch (e) {
    loading.value = false
    error.value = '文件读取失败，可能已被清理：' + (e && e.message ? e.message : e)
  }
})
</script>

<style scoped>
.office-preview-body {
  height: 75vh;
  overflow: auto;
}
</style>