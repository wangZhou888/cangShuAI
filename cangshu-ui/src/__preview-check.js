import { createApp, h } from 'vue'
import ElementPlus from 'element-plus'
import OfficePreview from '@/components/OfficePreview/index.vue'

export function mountPreview(file) {
  const host = document.createElement('div')
  host.id = 'preview-check-host'
  document.body.appendChild(host)
  const app = createApp({ render: () => h(OfficePreview, { file }) })
  app.use(ElementPlus)
  app.mount(host)
  return () => { app.unmount(); host.remove() }
}