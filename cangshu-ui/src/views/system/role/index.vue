<template>
  <div class="app-container">
    <el-form v-show="showSearch" ref="queryForm" :model="queryParams" :inline="true" label-width="68px">
      <el-form-item label="角色名称" prop="roleName">
        <el-input v-model="queryParams.roleName" placeholder="请输入角色名称" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="权限字符" prop="roleKey">
        <el-input v-model="queryParams.roleKey" placeholder="请输入权限字符" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="状态" prop="status">
        <el-select v-model="queryParams.status" placeholder="角色状态" clearable style="width: 180px">
          <el-option v-for="dict in dictOptions.sys_normal_disable" :key="dict.dictValue" :label="dict.dictLabel" :value="dict.dictValue" />
        </el-select>
      </el-form-item>
      <el-form-item label="创建时间">
        <el-date-picker
          v-model="dateRange"
          type="daterange"
          value-format="YYYY-MM-DD"
          range-separator="-"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          style="width: 240px"
        />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="handleQuery">搜索</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button v-hasPermi="['system:role:add']" type="primary" plain @click="handleAdd">新增</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['system:role:edit']" type="success" plain :disabled="single" @click="handleUpdate">修改</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['system:role:remove']" type="danger" plain :disabled="multiple" @click="handleDelete">删除</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['system:role:export']" type="warning" plain @click="handleExport">导出</el-button>
      </el-col>
      <right-toolbar v-model:show-search="showSearch" @query-table="getList" />
    </el-row>

    <el-table v-loading="loading" :data="roleList" @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="55" align="center" />
      <el-table-column label="角色编号" prop="roleId" width="100" />
      <el-table-column label="角色名称" prop="roleName" :show-overflow-tooltip="true" />
      <el-table-column label="权限字符" prop="roleKey" :show-overflow-tooltip="true" />
      <el-table-column label="显示顺序" prop="roleSort" width="90" align="center" />
      <el-table-column label="状态" align="center" width="80">
        <template v-slot:default="scope">
          <el-switch
            v-model="scope.row.status"
            active-value="0"
            inactive-value="1"
            :disabled="scope.row.roleId === 1"
            @change="handleStatusChange(scope.row)"
          />
        </template>
      </el-table-column>
      <el-table-column label="创建时间" align="center" prop="createTime" width="160">
        <template v-slot:default="scope">
          <span>{{ parseTime(scope.row.createTime, '{y}-{m}-{d} {h}:{i}:{s}') }}</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" align="center" width="240" class-name="small-padding fixed-width">
        <template v-slot:default="scope">
          <el-button v-if="scope.row.roleId !== 1" v-hasPermi="['system:role:edit']" link type="primary" @click="handleUpdate(scope.row)">修改</el-button>
          <el-button v-if="scope.row.roleId !== 1" v-hasPermi="['system:role:edit']" link type="primary" @click="handleDataScope(scope.row)">数据权限</el-button>
          <el-button v-if="scope.row.roleId !== 1" v-hasPermi="['system:role:edit']" link type="primary" @click="handleAuthUser(scope.row)">分配用户</el-button>
          <el-button v-if="scope.row.roleId !== 1" v-hasPermi="['system:role:remove']" link type="danger" @click="handleDelete(scope.row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" :total="total" @pagination="getList" />

    <!-- 新增 / 修改角色 -->
    <el-dialog v-model="open" :title="title" width="600px" append-to-body>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="角色名称" prop="roleName">
          <el-input v-model="form.roleName" placeholder="请输入角色名称" />
        </el-form-item>
        <el-form-item prop="roleKey">
          <template v-slot:label>
            <span>
              <el-tooltip content="控制器中定义的权限字符，如：@PreAuthorize(`@ss.hasRole('admin')`)" placement="top">
                <el-icon><QuestionFilled /></el-icon>
              </el-tooltip>
              权限字符
            </span>
          </template>
          <el-input v-model="form.roleKey" placeholder="请输入权限字符" />
        </el-form-item>
        <el-form-item label="角色顺序" prop="roleSort">
          <el-input-number v-model="form.roleSort" :min="0" controls-position="right" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio v-for="dict in dictOptions.sys_normal_disable" :key="dict.dictValue" :value="dict.dictValue">{{ dict.dictLabel }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="菜单权限">
          <el-checkbox v-model="menuExpand" @change="handleMenuExpand">展开/折叠</el-checkbox>
          <el-checkbox v-model="form.menuCheckStrictly">父子联动</el-checkbox>
          <el-tree
            ref="menuRef"
            :data="menuOptions"
            :props="{ label: 'menuName', children: 'children' }"
            node-key="menuId"
            show-checkbox
            :check-strictly="!form.menuCheckStrictly"
            empty-text="加载中，请稍候"
          />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="3" placeholder="请输入内容" />
        </el-form-item>
      </el-form>
      <template v-slot:footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitForm">确 定</el-button>
          <el-button @click="cancel">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 分配数据权限 -->
    <el-dialog v-model="dataScopeOpen" title="分配数据权限" width="600px" append-to-body>
      <el-form :model="form" label-width="100px">
        <el-form-item label="角色名称">
          <el-input v-model="form.roleName" disabled />
        </el-form-item>
        <el-form-item label="权限字符">
          <el-input v-model="form.roleKey" disabled />
        </el-form-item>
        <el-form-item label="权限范围">
          <el-select v-model="form.dataScope" style="width: 100%">
            <el-option v-for="dict in dictOptions.sys_data_scope" :key="dict.dictValue" :label="dict.dictLabel" :value="dict.dictValue" />
          </el-select>
        </el-form-item>
        <el-form-item v-show="form.dataScope === '2'" label="数据权限">
          <el-checkbox v-model="form.deptCheckStrictly">父子联动</el-checkbox>
          <el-tree
            ref="deptRef"
            :data="deptOptions"
            :props="{ label: 'deptName', children: 'children' }"
            node-key="deptId"
            show-checkbox
            :check-strictly="!form.deptCheckStrictly"
            empty-text="加载中，请稍候"
          />
        </el-form-item>
      </el-form>
      <template v-slot:footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitDataScope">确 定</el-button>
          <el-button @click="dataScopeOpen = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script>
import { listRole, getRole, delRole, addRole, updateRole, changeRoleStatus, dataScope, deptTreeSelect } from '@/api/system/role'
import { treeselect as menuTreeselect, roleMenuTreeselect } from '@/api/system/menu'
import { getDicts } from '@/api/system/dict/data'

export default {
  name: 'Role',
  data() {
    return {
      loading: true,
      showSearch: true,
      ids: [],
      single: true,
      multiple: true,
      total: 0,
      roleList: [],
      menuOptions: [],
      deptOptions: [],
      title: '',
      open: false,
      dataScopeOpen: false,
      menuExpand: false,
      dateRange: [],
      dictOptions: {},
      queryParams: {
        pageNum: 1,
        pageSize: 10,
        roleName: null,
        roleKey: null,
        status: null
      },
      form: {},
      rules: {
        roleName: [{ required: true, message: '角色名称不能为空', trigger: 'blur' }],
        roleKey: [{ required: true, message: '权限字符不能为空', trigger: 'blur' }],
        roleSort: [{ required: true, message: '角色顺序不能为空', trigger: 'blur' }]
      }
    }
  },
  created() {
    this.getList()
    this.loadDicts('sys_normal_disable')
    this.loadDicts('sys_data_scope')
  },
  methods: {
    loadDicts(type) {
      getDicts(type).then(res => {
        this.dictOptions[type] = res.data
      })
    },
    getList() {
      this.loading = true
      listRole(this.addDateRange(this.queryParams, this.dateRange)).then(res => {
        this.roleList = res.data.rows
        this.total = res.data.total
        this.loading = false
      })
    },
    handleQuery() {
      this.queryParams.pageNum = 1
      this.getList()
    },
    resetQuery() {
      this.dateRange = []
      this.resetForm('queryForm')
      this.handleQuery()
    },
    handleSelectionChange(selection) {
      this.ids = selection.map(item => item.roleId)
      this.single = selection.length !== 1
      this.multiple = !selection.length
    },
    handleStatusChange(row) {
      const text = row.status === '0' ? '启用' : '停用'
      const status = row.status
      this.$modal.confirm('确认要"' + text + '""' + row.roleName + '"角色吗？').then(() => {
        return changeRoleStatus(row.roleId, status)
      }).then(() => {
        this.$modal.msgSuccess(text + '成功')
      }).catch(() => {
        row.status = status === '0' ? '1' : '0'
      })
    },
    handleMenuExpand(expand) {
      const nodes = this.$refs.menuRef.store._getAllNodes()
      nodes.forEach(node => {
        node.expanded = expand
      })
    },
    handleAdd() {
      this.reset()
      this.form = { roleSort: 0, status: '0', menuCheckStrictly: true, deptCheckStrictly: true }
      menuTreeselect().then(res => {
        this.menuOptions = this.handleTree(res.data, 'menuId')
        this.open = true
        this.title = '新增角色'
      })
    },
    handleUpdate(row) {
      this.reset()
      const roleId = row ? row.roleId : this.ids[0]
      getRole(roleId).then(res => {
        this.form = res.data
        this.form.menuCheckStrictly = res.data.menuCheckStrictly !== false
        roleMenuTreeselect(roleId).then(resp => {
          this.menuOptions = this.handleTree(resp.data.menus, 'menuId')
          this.$nextTick(() => {
            this.$refs.menuRef.setCheckedKeys(resp.data.checkedKeys)
          })
        })
        this.open = true
        this.title = '修改角色'
      })
    },
    submitForm() {
      const formRef = this.$refs.formRef
      formRef.validate(valid => {
        if (!valid) {
          return
        }
        if (this.form.menuCheckStrictly) {
          this.form.menuIds = this.$refs.menuRef.getCheckedKeys()
        } else {
          this.form.menuIds = this.expandCheckedKeys(this.menuOptions, this.$refs.menuRef.getCheckedKeys(), 'menuId')
        }
        const action = this.form.roleId ? updateRole : addRole
        action(this.form).then(() => {
          this.$modal.msgSuccess(this.form.roleId ? '修改成功' : '新增成功')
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
      this.menuOptions = []
      this.menuExpand = false
    },
    handleDataScope(row) {
      this.reset()
      this.form = { roleId: row.roleId, roleName: row.roleName, roleKey: row.roleKey, dataScope: row.dataScope || '1', deptCheckStrictly: true }
      deptTreeSelect(row.roleId).then(res => {
        this.deptOptions = this.handleTree(res.data.depts, 'deptId')
        this.$nextTick(() => {
          this.$refs.deptRef.setCheckedKeys(res.data.checkedKeys)
        })
        this.dataScopeOpen = true
      })
    },
    submitDataScope() {
      const data = { ...this.form, deptIds: [] }
      if (data.dataScope === '2') {
        let checkedKeys = this.$refs.deptRef.getCheckedKeys()
        if (data.deptCheckStrictly) {
          checkedKeys = checkedKeys.concat(this.$refs.deptRef.getHalfCheckedKeys())
        } else {
          checkedKeys = this.expandCheckedKeys(this.deptOptions, checkedKeys, 'deptId')
        }
        data.deptIds = checkedKeys
      }
      dataScope(data).then(() => {
        this.$modal.msgSuccess('修改成功')
        this.dataScopeOpen = false
        this.getList()
      })
    },
    handleAuthUser(row) {
      this.$router.push('/system/role-auth/user/' + row.roleId)
    },
    handleDelete(row) {
      const roleIds = row ? [row.roleId] : this.ids
      this.$modal.confirm('是否确认删除角色编号为"' + roleIds + '"的数据项？').then(() => {
        return delRole(roleIds.join(','))
      }).then(() => {
        this.getList()
        this.$modal.msgSuccess('删除成功')
      })
    },
    handleExport() {
      this.download('system/role/export', this.addDateRange(this.queryParams, this.dateRange), 'role.xlsx')
    },
    expandCheckedKeys(tree, checkedKeys, idField) {
      const allKeys = []
      const queue = [...tree]
      while (queue.length) {
        const node = queue.shift()
        if (node.children) {
          queue.push(...node.children)
        }
        if (checkedKeys.includes(node[idField]) || allKeys.includes(node[idField])) {
          if (node.children) {
            node.children.forEach(child => allKeys.push(child[idField]))
          }
          allKeys.push(node[idField])
        }
      }
      return allKeys
    }
  }
}
</script>