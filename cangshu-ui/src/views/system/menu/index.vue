<template>
  <div class="app-container">
    <el-form v-show="showSearch" ref="queryForm" :model="queryParams" :inline="true" label-width="68px">
      <el-form-item label="菜单名称" prop="menuName">
        <el-input v-model="queryParams.menuName" placeholder="请输入菜单名称" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="状态" prop="status">
        <el-select v-model="queryParams.status" placeholder="菜单状态" clearable style="width: 180px">
          <el-option v-for="dict in dictOptions.sys_normal_disable" :key="dict.dictValue" :label="dict.dictLabel" :value="dict.dictValue" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="handleQuery">搜索</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button v-hasPermi="['system:menu:add']" type="primary" plain @click="handleAdd">新增</el-button>
      </el-col>
      <right-toolbar v-model:show-search="showSearch" @query-table="getList" />
    </el-row>

    <el-table v-loading="loading" :data="menuList" row-key="menuId" :tree-props="{ children: 'children' }" default-expand-all>
      <el-table-column label="菜单名称" prop="menuName" :show-overflow-tooltip="true" width="200" />
      <el-table-column label="图标" align="center" width="70">
        <template v-slot:default="scope">
          <el-icon v-if="scope.row.icon && scope.row.icon !== '#'"><component :is="resolveIcon(scope.row.icon)" /></el-icon>
        </template>
      </el-table-column>
      <el-table-column label="排序" prop="orderNum" width="70" align="center" />
      <el-table-column label="权限标识" prop="perms" :show-overflow-tooltip="true" />
      <el-table-column label="组件路径" prop="component" :show-overflow-tooltip="true" />
      <el-table-column label="状态" align="center" width="80">
        <template v-slot:default="scope">
          <dict-tag :options="dictOptions.sys_normal_disable" :value="scope.row.status" />
        </template>
      </el-table-column>
      <el-table-column label="创建时间" align="center" prop="createTime" width="160">
        <template v-slot:default="scope">
          <span>{{ parseTime(scope.row.createTime, '{y}-{m}-{d}') }}</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" align="center" width="160" class-name="small-padding fixed-width">
        <template v-slot:default="scope">
          <el-button v-hasPermi="['system:menu:edit']" link type="primary" @click="handleUpdate(scope.row)">修改</el-button>
          <el-button v-hasPermi="['system:menu:remove']" link type="danger" @click="handleDelete(scope.row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- 新增 / 修改菜单 -->
    <el-dialog v-model="open" :title="title" width="720px" append-to-body>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-row>
          <el-col :span="24">
            <el-form-item label="上级菜单">
              <el-tree-select
                v-model="form.parentId"
                :data="menuOptions"
                :props="{ value: 'menuId', label: 'menuName', children: 'children' }"
                value-key="menuId"
                placeholder="选择上级菜单"
                check-strictly
                clearable
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="菜单类型" prop="menuType">
              <el-radio-group v-model="form.menuType">
                <el-radio value="M">目录</el-radio>
                <el-radio value="C">菜单</el-radio>
                <el-radio value="F">按钮</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col v-if="form.menuType !== 'F'" :span="12">
            <el-form-item label="菜单图标" prop="icon">
              <icon-select v-model="form.icon" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="菜单名称" prop="menuName">
              <el-input v-model="form.menuName" placeholder="请输入菜单名称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="显示排序" prop="orderNum">
              <el-input-number v-model="form.orderNum" :min="0" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col v-if="form.menuType !== 'F'" :span="12">
            <el-form-item prop="isFrame">
              <template v-slot:label>
                <span>
                  <el-tooltip content="选择是外链则路由地址需要以 http(s):// 开头" placement="top">
                    <el-icon><QuestionFilled /></el-icon>
                  </el-tooltip>
                  是否外链
                </span>
              </template>
              <el-radio-group v-model="form.isFrame">
                <el-radio value="0">是</el-radio>
                <el-radio value="1">否</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col v-if="form.menuType !== 'F'" :span="12">
            <el-form-item prop="path">
              <template v-slot:label>
                <span>
                  <el-tooltip content="访问的路由地址，如：user；若为外链需以 http(s):// 开头" placement="top">
                    <el-icon><QuestionFilled /></el-icon>
                  </el-tooltip>
                  路由地址
                </span>
              </template>
              <el-input v-model="form.path" placeholder="请输入路由地址" />
            </el-form-item>
          </el-col>
          <el-col v-if="form.menuType === 'C'" :span="12">
            <el-form-item prop="component">
              <template v-slot:label>
                <span>
                  <el-tooltip content="访问的组件路径，如：system/user/index，默认在 views 目录下" placement="top">
                    <el-icon><QuestionFilled /></el-icon>
                  </el-tooltip>
                  组件路径
                </span>
              </template>
              <el-input v-model="form.component" placeholder="请输入组件路径" />
            </el-form-item>
          </el-col>
          <el-col v-if="form.menuType === 'C'" :span="12">
            <el-form-item prop="routeName">
              <template v-slot:label>
                <span>
                  <el-tooltip content="路由名称（Vue3 需保持唯一），如：User" placement="top">
                    <el-icon><QuestionFilled /></el-icon>
                  </el-tooltip>
                  路由名称
                </span>
              </template>
              <el-input v-model="form.routeName" placeholder="请输入路由名称" />
            </el-form-item>
          </el-col>
          <el-col v-if="form.menuType !== 'M'" :span="12">
            <el-form-item prop="perms">
              <template v-slot:label>
                <span>
                  <el-tooltip content="控制器中定义的权限标识，如：system:user:list" placement="top">
                    <el-icon><QuestionFilled /></el-icon>
                  </el-tooltip>
                  权限字符
                </span>
              </template>
              <el-input v-model="form.perms" placeholder="请输入权限标识" maxlength="100" />
            </el-form-item>
          </el-col>
          <el-col v-if="form.menuType === 'C'" :span="12">
            <el-form-item prop="query">
              <template v-slot:label>
                <span>
                  <el-tooltip content='路由参数 JSON 字符串，如：{"id": 1, "name": "cangshu"}' placement="top">
                    <el-icon><QuestionFilled /></el-icon>
                  </el-tooltip>
                  路由参数
                </span>
              </template>
              <el-input v-model="form.query" placeholder='请输入路由参数（JSON）' />
            </el-form-item>
          </el-col>
          <el-col v-if="form.menuType === 'C'" :span="12">
            <el-form-item prop="isCache">
              <template v-slot:label>
                <span>
                  <el-tooltip content="选择是则会被 keep-alive 缓存" placement="top">
                    <el-icon><QuestionFilled /></el-icon>
                  </el-tooltip>
                  是否缓存
                </span>
              </template>
              <el-radio-group v-model="form.isCache">
                <el-radio value="0">缓存</el-radio>
                <el-radio value="1">不缓存</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col v-if="form.menuType !== 'F'" :span="12">
            <el-form-item label="显示状态" prop="visible">
              <el-radio-group v-model="form.visible">
                <el-radio v-for="dict in dictOptions.sys_show_hide" :key="dict.dictValue" :value="dict.dictValue">{{ dict.dictLabel }}</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="菜单状态" prop="status">
              <el-radio-group v-model="form.status">
                <el-radio v-for="dict in dictOptions.sys_normal_disable" :key="dict.dictValue" :value="dict.dictValue">{{ dict.dictLabel }}</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template v-slot:footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitForm">确 定</el-button>
          <el-button @click="cancel">取 消</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script>
import { listMenu, getMenu, delMenu, addMenu, updateMenu, treeselect } from '@/api/system/menu'
import { getDicts } from '@/api/system/dict/data'
import IconSelect from '@/components/IconSelect/index.vue'

export default {
  name: 'Menu',
  components: { IconSelect },
  data() {
    return {
      loading: true,
      showSearch: true,
      menuList: [],
      menuOptions: [],
      title: '',
      open: false,
      dictOptions: {},
      queryParams: {
        menuName: null,
        status: null
      },
      form: {},
      rules: {
        menuName: [{ required: true, message: '菜单名称不能为空', trigger: 'blur' }],
        orderNum: [{ required: true, message: '菜单顺序不能为空', trigger: 'blur' }],
        path: [{ required: false, message: '路由地址不能为空', trigger: 'blur' }]
      }
    }
  },
  created() {
    this.getList()
    this.loadDicts('sys_normal_disable')
    this.loadDicts('sys_show_hide')
  },
  methods: {
    loadDicts(type) {
      getDicts(type).then(res => {
        this.dictOptions[type] = res.data
      })
    },
    getList() {
      this.loading = true
      listMenu(this.queryParams).then(res => {
        // 后端已返回树结构；这里去掉叶子节点的空 children 数组，
        // 否则 el-table 树形 + default-expand-all 会把 children:[] 当作可展开父节点，导致持续重排/组件反复重建
        this.menuList = this.normalizeTree(res.data)
        this.loading = false
      })
    },
    normalizeTree(list) {
      if (!Array.isArray(list)) {
        return []
      }
      list.forEach(node => {
        if (node.children && node.children.length) {
          this.normalizeTree(node.children)
        } else {
          delete node.children
        }
      })
      return list
    },
    // 从全局已注册组件表取“图标组件对象”再渲染；避免 :is 传字符串时命中组件自身 name（本页 name='Menu' 与图标 'Menu' 同名）导致递归自引用
    resolveIcon(name) {
      return this.$.appContext.components[name] || null
    },
    listMenuOptions() {
      treeselect().then(res => {
        this.menuOptions = [{ menuId: 0, menuName: '主类目', children: this.handleTree(res.data, 'menuId') }]
      })
    },
    handleQuery() {
      this.getList()
    },
    resetQuery() {
      this.resetForm('queryForm')
      this.handleQuery()
    },
    handleAdd(row) {
      this.reset()
      this.listMenuOptions()
      this.form = { parentId: row && row.menuId ? row.menuId : 0, menuType: 'M', orderNum: 0, isFrame: '1', isCache: '0', visible: '0', status: '0' }
      this.open = true
      this.title = '新增菜单'
    },
    handleUpdate(row) {
      this.reset()
      this.listMenuOptions()
      getMenu(row.menuId).then(res => {
        this.form = res.data
        this.form.parentId = res.data.parentId && res.data.parentId !== 0 ? res.data.parentId : 0
        this.open = true
        this.title = '修改菜单'
      })
    },
    submitForm() {
      const formRef = this.$refs.formRef
      formRef.validate(valid => {
        if (!valid) {
          return
        }
        const action = this.form.menuId ? updateMenu : addMenu
        action(this.form).then(() => {
          this.$modal.msgSuccess(this.form.menuId ? '修改成功' : '新增成功')
          this.open = false
          this.getList()
        })
      })
    },
    cancel() {
      this.open = false
      this.reset()
    },
    reset() {
      this.form = {}
      this.resetForm('formRef')
    },
    handleDelete(row) {
      this.$modal.confirm('是否确认删除名称为"' + row.menuName + '"的数据项？').then(() => {
        return delMenu(row.menuId)
      }).then(() => {
        this.getList()
        this.$modal.msgSuccess('删除成功')
      })
    }
  }
}
</script>