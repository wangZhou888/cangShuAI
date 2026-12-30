/**
 * 通用工具方法（与 RuoYi 前端约定保持一致）
 */

/**
 * 构造树型结构数据
 * @param {*} data 数据源
 * @param {*} id id 字段 默认 id
 * @param {*} parentId 父节点字段 默认 parentId
 * @param {*} children 孩子节点字段 默认 children
 */
export function handleTree(data, id, parentId, children) {
  const config = {
    id: id || 'id',
    parentId: parentId || 'parentId',
    childrenList: children || 'children'
  }

  const childrenListMap = {}
  const nodeIds = {}
  const tree = []

  for (const d of data) {
    const pid = d[config.parentId]
    if (childrenListMap[pid] == null) {
      childrenListMap[pid] = []
    }
    nodeIds[d[config.id]] = d
    childrenListMap[pid].push(d)
  }

  for (const d of data) {
    const pid = d[config.parentId]
    if (nodeIds[pid] == null) {
      tree.push(d)
    }
  }

  function adaptToChildrenList(o) {
    if (childrenListMap[o[config.id]] !== null) {
      o[config.childrenList] = childrenListMap[o[config.id]]
    }
    if (o[config.childrenList]) {
      o[config.childrenList].forEach(c => adaptToChildrenList(c))
    }
  }

  tree.forEach(t => adaptToChildrenList(t))
  return tree
}

/**
 * 日期格式化
 * @param {string|number|Date} time
 * @param {string} pattern 如 '{y}-{m}-{d} {h}:{i}:{s}'
 */
export function parseTime(time, pattern) {
  if (arguments.length === 0 || !time) {
    return null
  }
  const format = pattern || '{y}-{m}-{d} {h}:{i}:{s}'
  let date
  if (typeof time === 'object') {
    date = time
  } else {
    if (typeof time === 'string' && /^[0-9]+$/.test(time)) {
      time = parseInt(time)
    } else if (typeof time === 'string') {
      time = time.replace(/-/g, '/').replace('T', ' ').replace(/\.[\d]{3}Z/, '')
    }
    if (typeof time === 'number' && time.toString().length === 10) {
      time = time * 1000
    }
    date = new Date(time)
  }
  const formatObj = {
    y: date.getFullYear(),
    m: date.getMonth() + 1,
    d: date.getDate(),
    h: date.getHours(),
    i: date.getMinutes(),
    s: date.getSeconds(),
    a: date.getDay()
  }
  return format.replace(/{([ymdhisa])+}/g, (result, key) => {
    let value = formatObj[key]
    if (key === 'a') {
      return ['日', '一', '二', '三', '四', '五', '六'][value]
    }
    if (result.length > 0 && value < 10) {
      value = '0' + value
    }
    return value || 0
  })
}

/**
 * 重置表单
 * @param {String} refName 表单 ref 名称
 */
export function resetForm(refName) {
  if (this.$refs[refName] && this.$refs[refName].resetFields) {
    this.$refs[refName].resetFields()
  }
}

/**
 * 添加日期范围（beginTime/endTime），并删除临时字段
 * 注意：入参 params 与返回值是同一引用，此处只负责附加日期字段，
 * 绝不能重置 pageNum（否则列表页翻页会被 getList 同步打回第 1 页），
 * 页码重置由各自的 handleQuery 负责
 */
export function addDateRange(params, dateRange, propName) {
  let search = params
  search.params = typeof search.params === 'object' && search.params !== null && !Array.isArray(search.params) ? search.params : {}
  dateRange = Array.isArray(dateRange) ? dateRange : []
  if (typeof propName === 'undefined') {
    search.params['beginTime'] = dateRange[0]
    search.params['endTime'] = dateRange[1]
  } else {
    search.params['begin' + propName] = dateRange[0]
    search.params['end' + propName] = dateRange[1]
  }
  return search
}

/**
 * 回显数据字典
 */
export function selectDictLabel(datas, value) {
  if (value === undefined) {
    return ''
  }
  const actions = []
  Object.keys(datas).some((key) => {
    if (datas[key].value === '' + value) {
      actions.push(datas[key].label)
      return true
    }
  })
  if (actions.length === 0) {
    actions.push(value)
  }
  return actions.join('')
}

/**
 * 回显数据字典（字符串、数组）
 */
export function selectDictValue(datas, label) {
  if (label === undefined || label === null) {
    return ''
  }
  const actions = []
  Object.keys(datas).some((key) => {
    if (datas[key].label === '' + label) {
      actions.push(datas[key].value)
      return true
    }
  })
  return actions.join('')
}

/**
 * 字符串格式化
 */
export function sprintf(str) {
  for (let i = 0; i < arguments.length - 1; i++) {
    str = str.replace(new RegExp('\\{' + i + '\\}', 'gm'), arguments[i + 1])
  }
  return str
}

/**
 * 参数处理（对象转 url 参数串）
 */
export function tansParams(params) {
  let result = ''
  for (const propName of Object.keys(params)) {
    const value = params[propName]
    const part = encodeURIComponent(propName) + '='
    if (value !== null && value !== '' && typeof value !== 'undefined') {
      if (typeof value === 'object') {
        for (const key of Object.keys(value)) {
          if (value[key] !== null && value[key] !== '' && typeof value[key] !== 'undefined') {
            const params = propName + '[' + key + ']'
            const subPart = encodeURIComponent(params) + '='
            result += subPart + encodeURIComponent(value[key]) + '&'
          }
        }
      } else {
        result += part + encodeURIComponent(value) + '&'
      }
    }
  }
  return result
}

/**
 * 验证是否为 blob
 */
export function blobValidate(data) {
  return data.type !== 'application/json'
}

/**
 * 拼接后端服务地址（用于头像等静态资源）
 */
export function getServerUrl() {
  return import.meta.env.VITE_APP_BASE_API
}