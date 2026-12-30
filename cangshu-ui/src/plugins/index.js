import modal from './modal'
import tab from './tab'
import auth from './auth'
import cache from './cache'
import { download } from '@/utils/request'
import { parseTime, resetForm, addDateRange, selectDictLabel, selectDictValue, handleTree } from '@/utils/ruoyi'

// 全局挂载插件与方法
export default function install(app) {
  app.config.globalProperties.$modal = modal()
  app.config.globalProperties.$tab = tab()
  app.config.globalProperties.$auth = auth()
  app.config.globalProperties.$cache = cache

  app.config.globalProperties.download = download
  app.config.globalProperties.parseTime = parseTime
  app.config.globalProperties.resetForm = resetForm
  app.config.globalProperties.addDateRange = addDateRange
  app.config.globalProperties.selectDictLabel = selectDictLabel
  app.config.globalProperties.selectDictValue = selectDictValue
  app.config.globalProperties.handleTree = handleTree
}