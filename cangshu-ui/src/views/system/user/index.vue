<template>
  <div class="app-container">
    <el-row :gutter="20">
      <el-col :span="4" :xs="24">
        <el-input v-model="deptName" placeholder="请输入部门名称" clearable prefix-icon="Search" class="mb8" @keyup.enter="filterNode" />
        <el-tree
          ref="deptTreeRef"
          :data="deptOptions"
          :props="{ children: 'children', label: 'deptName' }"
          node-key="deptId"
          :expand-on-click-node="false"
          :filter-node-method="filterNode"
          default-expand-all
          highlight-current
          @node-click="handleNodeClick"
        />
      </el-col>
      <el-col :span="20" :xs="24">
        <el-form v-show="showSearch" ref="queryForm" :model="queryParams" :inline="true" label-width="68px">
          <el-form-item label="用户名称" prop="userName">
            <el-input v-model="queryParams.userName" placeholder="请输入用户名称" clearable style="width: 180px" @keyup.enter="handleQuery" />
          </el-form-item>
          <el-form-item label="手机号码" prop="phonenumber">
            <el-input v-model="queryParams.phonenumber" placeholder="请输入手机号码" clearable style="width: 180px" @keyup.enter="handleQuery" />
          </el-form-item>
          <el-form-item label="状态" prop="status">
            <el-select v-model="queryParams.status" placeholder="用户状态" clearable style="width: 180px">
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
            <el-button v-hasPermi="['system:user:add']" type="primary" plain @click="handleAdd">新增</el-button>
          </el-col>
          <el-col :span="1.5">
            <el-button v-hasPermi="['system:user:edit']" type="success" plain :disabled="single" @click="handleUpdate">修改</el-button>
          </el-col>
          <el-col :span="1.5">
            <el-button v-hasPermi="['system:user:remove']" type="danger" plain :disabled="multiple" @click="handleDelete">删除</el-button>
          </el-col>
          <el-col :span="1.5">
            <el-button v-hasPermi="['system:user:export']" type="warning" plain @click="handleExport">导出</el-button>
          </el-col>
          <el-col :span="1.5">
            <el-button v-hasPermi="['system:user:import']" type="info" plain @click="handleImport">导入</el-button>
          </el-col>
          <right-toolbar v-model:show-search="showSearch" @query-table="getList" />
        </el-row>

        <el-table v-loading="loading" :data="userList" @selection-change="handleSelectionChange">
          <el-table-column type="selection" width="50" align="center" />
          <el-table-column label="用户编号" align="center" prop="userId" width="90" />
          <el-table-column label="用户名称" align="center" prop="userName" :show-overflow-tooltip="true" />
          <el-table-column label="用户昵称" align="center" prop="nickName" :show-overflow-tooltip="true" />
          <el-table-column label="部门" align="center" prop="deptName" :show-overflow-tooltip="true" />
          <el-table-column label="手机号码" align="center" prop="phonenumber" width="120" />
          <el-table-column label="状态" align="center" width="80">
            <template v-slot:default="scope">
              <el-switch
                v-model="scope.row.status"
                active-value="0"
                inactive-value="1"
                :disabled="scope.row.userId === 1"
                @change="handleStatusChange(scope.row)"
              />
            </template>
          </el-table-column>
          <el-table-column label="创建时间" align="center" prop="createTime" width="160">
            <template v-slot:default="scope">
              <span>{{ parseTime(scope.row.createTime, '{y}-{m}-{d} {h}:{i}:{s}') }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" align="center" width="220" class-name="small-padding fixed-width">
            <template v-slot:default="scope">
              <el-button v-hasPermi="['system:user:edit']" link type="primary" @click="handleUpdate(scope.row)">修改</el-button>
              <el-button v-if="scope.row.userId !== 1" v-hasPermi="['system:user:remove']" link type="danger" @click="handleDelete(scope.row)">删除</el-button>
              <el-button v-if="scope.row.userId !== 1" v-hasPermi="['system:user:resetPwd']" link type="primary" @click="handleResetPwd(scope.row)">重置密码</el-button>
              <el-button v-if="scope.row.userId !== 1" v-hasPermi="['system:user:edit']" link type="primary" @click="handleAuthRole(scope.row)">分配角色</el-button>
            </template>
          </el-table-column>
        </el-table>

        <pagination v-show="total > 0" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" :total="total" @pagination="getList" />
      </el-col>
    </el-row>

    <!-- 新增 / 修改用户 -->
    <el-dialog v-model="open" :title="title" width="640px" append-to-body>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-row>
          <el-col :span="12">
            <el-form-item label="用户昵称" prop="nickName">
              <el-input v-model="form.nickName" placeholder="请输入用户昵称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="归属部门" prop="deptId">
              <el-tree-select
                v-model="form.deptId"
                :data="deptOptions"
                :props="{ value: 'deptId', label: 'deptName', children: 'children' }"
                value-key="deptId"
                placeholder="请选择归属部门"
                check-strictly
                clearable
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="手机号码" prop="phonenumber">
              <el-input v-model="form.phonenumber" placeholder="请输入手机号码" maxlength="11" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="邮箱" prop="email">
              <el-input v-model="form.email" placeholder="请输入邮箱" maxlength="50" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="用户名称" prop="userName">
              <el-input v-model="form.userName" placeholder="请输入用户名称" :disabled="!!form.userId" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item v-if="!form.userId" label="用户密码" prop="password">
              <el-input v-model="form.password" type="password" placeholder="请输入用户密码" show-password />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="用户性别">
              <el-select v-model="form.sex" placeholder="请选择性别" style="width: 100%">
                <el-option v-for="dict in dictOptions.sys_user_sex" :key="dict.dictValue" :label="dict.dictLabel" :value="dict.dictValue" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-radio-group v-model="form.status">
                <el-radio v-for="dict in dictOptions.sys_normal_disable" :key="dict.dictValue" :value="dict.dictValue">{{ dict.dictLabel }}</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="24">
            <el-form-item label="岗位">
              <el-select v-model="form.postIds" multiple placeholder="请选择岗位" style="width: 100%">
                <el-option v-for="post in postOptions" :key="post.postId" :label="post.postName" :value="post.postId" :disabled="post.status === '1'" />
              </el-select>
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

    <!-- 重置密码 -->
    <el-dialog v-model="resetPwdOpen" title="重置密码" width="420px" append-to-body>
      <el-form ref="pwdFormRef" :model="pwdForm" :rules="pwdRules" label-width="80px">
        <el-form-item label="新密码" prop="password">
          <el-input v-model="pwdForm.password" type="password" placeholder="请输入新密码" show-password />
        </el-form-item>
      </el-form>
      <template v-slot:footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitResetPwd">确 定</el-button>
          <el-button @click="resetPwdOpen = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 用户导入 -->
    <el-dialog v-model="upload.open" title="用户导入" width="400px" append-to-body>
      <el-upload
        ref="uploadRef"
        :limit="1"
        accept=".xlsx,.xls"
        :headers="upload.headers"
        :action="upload.url"
        :disabled="upload.isUploading"
        :on-progress="handleFileUploadProgress"
        :on-success="handleFileSuccess"
        :auto-upload="false"
        drag
      >
        <el-icon class="upload-icon"><UploadFilled /></el-icon>
        <div class="el-upload__text">将文件拖到此处，或<em>点击上传</em></div>
        <template v-slot:tip>
          <div class="el-upload__tip text-center">
            <div class="el-upload__tip">
              <el-checkbox v-model="upload.updateSupport" /> 是否更新已经存在的用户数据
            </div>
            <span>仅允许导入 xls、xlsx 格式文件。</span>
            <el-link type="primary" :underline="false" style="margin-left: 12px" @click="importTemplate">下载模板</el-link>
          </div>
        </template>
      </el-upload>
      <template v-slot:footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitFileForm">确 定</el-button>
          <el-button @click="upload.open = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script>
import { listUser, getUser, delUser, addUser, updateUser, resetUserPwd, changeUserStatus, deptTreeSelect } from '@/api/system/user'
import { optionselect as getPostOptionselect } from '@/api/system/post'
import { getDicts } from '@/api/system/dict/data'
import { getToken } from '@/utils/auth'

export default {
  name: 'User',
  data() {
    return {
      loading: true,
      showSearch: true,
      ids: [],
      single: true,
      multiple: true,
      total: 0,
      userList: [],
      deptOptions: [],
      postOptions: [],
      deptName: '',
      title: '',
      open: false,
      resetPwdOpen: false,
      dateRange: [],
      dictOptions: {},
      queryParams: {
        pageNum: 1,
        pageSize: 10,
        userName: null,
        phonenumber: null,
        status: null,
        deptId: null
      },
      form: {},
      pwdForm: {},
      upload: {
        open: false,
        isUploading: false,
        updateSupport: false,
        headers: { Authorization: 'Bearer ' + getToken() },
        url: import.meta.env.VITE_APP_BASE_API + '/system/user/importData'
      },
      rules: {
        userName: [
          { required: true, message: '用户名称不能为空', trigger: 'blur' },
          { min: 2, max: 20, message: '用户名称长度必须介于 2 和 20 之间', trigger: 'blur' }
        ],
        nickName: [{ required: true, message: '用户昵称不能为空', trigger: 'blur' }],
        password: [
          { required: true, message: '用户密码不能为空', trigger: 'blur' },
          { min: 5, max: 20, message: '用户密码长度必须介于 5 和 20 之间', trigger: 'blur' }
        ],
        email: [{ type: 'email', message: '请输入正确的邮箱地址', trigger: 'blur' }],
        phonenumber: [{ pattern: /^1[3-9]\d{9}$/, message: '请输入正确的手机号码', trigger: 'blur' }]
      },
      pwdRules: {
        password: [
          { required: true, message: '新密码不能为空', trigger: 'blur' },
          { min: 5, max: 20, message: '密码长度必须介于 5 和 20 之间', trigger: 'blur' }
        ]
      }
    }
  },
  watch: {
    deptName(val) {
      this.$refs.deptTreeRef.filter(val)
    }
  },
  created() {
    this.getDeptTree()
    this.getList()
    this.getPostOptions()
    this.loadDicts('sys_normal_disable')
    this.loadDicts('sys_user_sex')
  },
  methods: {
    getDeptTree() {
      deptTreeSelect().then(res => {
        this.deptOptions = this.handleTree(res.data, 'deptId')
      })
    },
    getPostOptions() {
      getPostOptionselect().then(res => {
        this.postOptions = res.data
      })
    },
    loadDicts(type) {
      getDicts(type).then(res => {
        this.dictOptions[type] = res.data
      })
    },
    getList() {
      this.loading = true
      listUser(this.addDateRange(this.queryParams, this.dateRange)).then(res => {
        this.userList = res.data.rows
        this.total = res.data.total
        this.loading = false
      })
    },
    filterNode(value, data) {
      if (!value) {
        return true
      }
      return data.deptName.includes(value)
    },
    handleNodeClick(data) {
      this.queryParams.deptId = data.deptId
      this.handleQuery()
    },
    handleQuery() {
      this.queryParams.pageNum = 1
      this.getList()
    },
    resetQuery() {
      this.dateRange = []
      this.queryParams.deptId = null
      this.resetForm('queryForm')
      this.$refs.deptTreeRef.setCurrentKey(null)
      this.handleQuery()
    },
    handleSelectionChange(selection) {
      this.ids = selection.map(item => item.userId)
      this.single = selection.length !== 1
      this.multiple = !selection.length
    },
    handleStatusChange(row) {
      const text = row.status === '0' ? '启用' : '停用'
      const status = row.status
      this.$modal.confirm('确认要"' + text + '""' + row.userName + '"用户吗？').then(() => {
        return changeUserStatus(row.userId, status)
      }).then(() => {
        this.$modal.msgSuccess(text + '成功')
      }).catch(() => {
        row.status = status === '0' ? '1' : '0'
      })
    },
    handleAdd() {
      this.reset()
      this.form = { deptId: null, postIds: [], sex: '0', status: '0' }
      this.open = true
      this.title = '新增用户'
    },
    handleUpdate(row) {
      this.reset()
      const userId = row ? row.userId : this.ids[0]
      getUser(userId).then(res => {
        this.form = res.data.user
        this.form.postIds = res.data.user.postIds || []
        this.open = true
        this.title = '修改用户'
      })
    },
    submitForm() {
      const formRef = this.$refs.formRef
      formRef.validate(valid => {
        if (!valid) {
          return
        }
        const action = this.form.userId ? updateUser : addUser
        action(this.form).then(() => {
          this.$modal.msgSuccess(this.form.userId ? '修改成功' : '新增成功')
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
    handleResetPwd(row) {
      this.pwdForm = { userId: row.userId, password: '' }
      this.resetPwdOpen = true
    },
    submitResetPwd() {
      const pwdFormRef = this.$refs.pwdFormRef
      pwdFormRef.validate(valid => {
        if (!valid) {
          return
        }
        resetUserPwd(this.pwdForm.userId, this.pwdForm.password).then(() => {
          this.$modal.msgSuccess('密码重置成功')
          this.resetPwdOpen = false
        })
      })
    },
    handleDelete(row) {
      const userIds = row ? [row.userId] : this.ids
      this.$modal.confirm('是否确认删除用户编号为"' + userIds + '"的数据项？').then(() => {
        return delUser(userIds.join(','))
      }).then(() => {
        this.getList()
        this.$modal.msgSuccess('删除成功')
      })
    },
    handleAuthRole(row) {
      this.$router.push('/system/user-auth/role/' + row.userId)
    },
    handleExport() {
      this.download('system/user/export', this.addDateRange(this.queryParams, this.dateRange), 'user.xlsx')
    },
    handleImport() {
      this.upload.open = true
      this.upload.isUploading = false
      this.upload.updateSupport = false
      this.$nextTick(() => {
        this.$refs.uploadRef.clearFiles()
      })
    },
    importTemplate() {
      this.download('system/user/importTemplate', {}, 'user_template.xlsx')
    },
    handleFileUploadProgress() {
      this.upload.isUploading = true
    },
    handleFileSuccess(res) {
      this.upload.open = false
      this.upload.isUploading = false
      this.$refs.uploadRef.clearFiles()
      this.$modal.alert(res.msg)
      this.getList()
    },
    submitFileForm() {
      this.$refs.uploadRef.submit()
    }
  }
}
</script>