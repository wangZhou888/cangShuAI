<template>
  <div class="app-container">
    <el-tabs v-model="activeTab">
      <el-tab-pane label="已分配用户" name="allocated">
        <el-form v-show="showSearch" :model="queryParams" :inline="true" label-width="68px">
          <el-form-item label="用户名称" prop="userName">
            <el-input v-model="queryParams.userName" placeholder="请输入用户名称" clearable style="width: 180px" @keyup.enter="handleQuery" />
          </el-form-item>
          <el-form-item label="手机号码" prop="phonenumber">
            <el-input v-model="queryParams.phonenumber" placeholder="请输入手机号码" clearable style="width: 180px" @keyup.enter="handleQuery" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="handleQuery">搜索</el-button>
            <el-button @click="resetQuery">重置</el-button>
          </el-form-item>
        </el-form>
        <el-row :gutter="10" class="mb8">
          <el-col :span="1.5">
            <el-button v-hasPermi="['system:role:edit']" type="danger" plain :disabled="multiple" @click="cancelAuthUserAll">取消授权</el-button>
          </el-col>
          <right-toolbar v-model:show-search="showSearch" @query-table="getList" />
        </el-row>
        <el-table v-loading="loading" :data="userList" @selection-change="handleSelectionChange">
          <el-table-column type="selection" width="55" align="center" />
          <el-table-column label="用户名称" prop="userName" :show-overflow-tooltip="true" />
          <el-table-column label="用户昵称" prop="nickName" :show-overflow-tooltip="true" />
          <el-table-column label="邮箱" prop="email" :show-overflow-tooltip="true" />
          <el-table-column label="手机" prop="phonenumber" :show-overflow-tooltip="true" />
          <el-table-column label="状态" align="center" prop="status">
            <template v-slot:default="scope">
              <dict-tag :options="dictOptions.sys_normal_disable" :value="scope.row.status" />
            </template>
          </el-table-column>
          <el-table-column label="创建时间" align="center" prop="createTime" width="160">
            <template v-slot:default="scope">
              <span>{{ parseTime(scope.row.createTime) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" align="center" width="100" class-name="small-padding fixed-width">
            <template v-slot:default="scope">
              <el-button v-hasPermi="['system:role:edit']" link type="danger" @click="cancelAuthUser(scope.row)">取消授权</el-button>
            </template>
          </el-table-column>
        </el-table>
        <pagination v-show="total > 0" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" :total="total" @pagination="getList" />
      </el-tab-pane>

      <el-tab-pane label="未分配用户" name="unallocated">
        <el-form v-show="showSearch" :model="unQueryParams" :inline="true" label-width="68px">
          <el-form-item label="用户名称" prop="userName">
            <el-input v-model="unQueryParams.userName" placeholder="请输入用户名称" clearable style="width: 180px" @keyup.enter="handleUnQuery" />
          </el-form-item>
          <el-form-item label="手机号码" prop="phonenumber">
            <el-input v-model="unQueryParams.phonenumber" placeholder="请输入手机号码" clearable style="width: 180px" @keyup.enter="handleUnQuery" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="handleUnQuery">搜索</el-button>
            <el-button @click="resetUnQuery">重置</el-button>
          </el-form-item>
        </el-form>
        <el-row :gutter="10" class="mb8">
          <el-col :span="1.5">
            <el-button v-hasPermi="['system:role:edit']" type="primary" plain :disabled="unMultiple" @click="selectAuthUserAll">批量授权</el-button>
          </el-col>
          <right-toolbar v-model:show-search="showSearch" @query-table="getUnallocatedList" />
        </el-row>
        <el-table v-loading="unLoading" :data="unUserList" @selection-change="handleUnSelectionChange">
          <el-table-column type="selection" width="55" align="center" />
          <el-table-column label="用户名称" prop="userName" :show-overflow-tooltip="true" />
          <el-table-column label="用户昵称" prop="nickName" :show-overflow-tooltip="true" />
          <el-table-column label="邮箱" prop="email" :show-overflow-tooltip="true" />
          <el-table-column label="手机" prop="phonenumber" :show-overflow-tooltip="true" />
          <el-table-column label="状态" align="center" prop="status">
            <template v-slot:default="scope">
              <dict-tag :options="dictOptions.sys_normal_disable" :value="scope.row.status" />
            </template>
          </el-table-column>
          <el-table-column label="创建时间" align="center" prop="createTime" width="160">
            <template v-slot:default="scope">
              <span>{{ parseTime(scope.row.createTime) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" align="center" width="100" class-name="small-padding fixed-width">
            <template v-slot:default="scope">
              <el-button v-hasPermi="['system:role:edit']" link type="primary" @click="selectAuthUser(scope.row)">授权</el-button>
            </template>
          </el-table-column>
        </el-table>
        <pagination v-show="unTotal > 0" v-model:page="unQueryParams.pageNum" v-model:limit="unQueryParams.pageSize" :total="unTotal" @pagination="getUnallocatedList" />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script>
import { allocatedUserList, unallocatedUserList, authUserCancel, authUserCancelAll, authUserSelectAll } from '@/api/system/role'
import { getDicts } from '@/api/system/dict/data'

export default {
  name: 'AuthUser',
  data() {
    return {
      roleId: undefined,
      activeTab: 'allocated',
      loading: true,
      unLoading: true,
      showSearch: true,
      multiple: true,
      unMultiple: true,
      total: 0,
      unTotal: 0,
      userList: [],
      unUserList: [],
      ids: [],
      unIds: [],
      dictOptions: {},
      queryParams: {
        pageNum: 1,
        pageSize: 10,
        roleId: undefined,
        userName: null,
        phonenumber: null
      },
      unQueryParams: {
        pageNum: 1,
        pageSize: 10,
        roleId: undefined,
        userName: null,
        phonenumber: null
      }
    }
  },
  created() {
    this.roleId = this.$route.params && this.$route.params.roleId
    this.queryParams.roleId = this.roleId
    this.unQueryParams.roleId = this.roleId
    this.getList()
    this.getUnallocatedList()
    getDicts('sys_normal_disable').then(res => {
      this.dictOptions['sys_normal_disable'] = res.data
    })
  },
  methods: {
    getList() {
      this.loading = true
      allocatedUserList(this.queryParams).then(res => {
        this.userList = res.data.rows
        this.total = res.data.total
        this.loading = false
      })
    },
    getUnallocatedList() {
      this.unLoading = true
      unallocatedUserList(this.unQueryParams).then(res => {
        this.unUserList = res.data.rows
        this.unTotal = res.data.total
        this.unLoading = false
      })
    },
    handleQuery() {
      this.queryParams.pageNum = 1
      this.getList()
    },
    resetQuery() {
      this.queryParams.userName = null
      this.queryParams.phonenumber = null
      this.handleQuery()
    },
    handleUnQuery() {
      this.unQueryParams.pageNum = 1
      this.getUnallocatedList()
    },
    resetUnQuery() {
      this.unQueryParams.userName = null
      this.unQueryParams.phonenumber = null
      this.handleUnQuery()
    },
    handleSelectionChange(selection) {
      this.ids = selection.map(item => item.userId)
      this.multiple = !selection.length
    },
    handleUnSelectionChange(selection) {
      this.unIds = selection.map(item => item.userId)
      this.unMultiple = !selection.length
    },
    cancelAuthUser(row) {
      this.$modal.confirm('确认要取消该用户"' + row.userName + '"角色吗？').then(() => {
        return authUserCancel({ roleId: this.roleId, userId: row.userId })
      }).then(() => {
        this.getList()
        this.getUnallocatedList()
        this.$modal.msgSuccess('取消授权成功')
      })
    },
    cancelAuthUserAll() {
      this.$modal.confirm('是否取消选中用户授权数据项？').then(() => {
        return authUserCancelAll({ roleId: this.roleId, userIds: this.ids })
      }).then(() => {
        this.getList()
        this.getUnallocatedList()
        this.$modal.msgSuccess('取消授权成功')
      })
    },
    selectAuthUser(row) {
      const userIds = row ? [row.userId] : this.unIds
      this.$modal.confirm('是否授权选中用户数据项？').then(() => {
        return authUserSelectAll({ roleId: this.roleId, userIds })
      }).then(() => {
        this.getList()
        this.getUnallocatedList()
        this.$modal.msgSuccess('授权成功')
      })
    },
    selectAuthUserAll() {
      this.selectAuthUser(null)
    }
  }
}
</script>