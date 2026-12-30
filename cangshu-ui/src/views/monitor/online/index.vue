<template>
  <div class="app-container">
    <el-form v-show="showSearch" ref="queryForm" :model="queryParams" :inline="true" label-width="68px">
      <el-form-item label="登录地址" prop="ipaddr">
        <el-input v-model="queryParams.ipaddr" placeholder="请输入登录地址" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="用户名称" prop="userName">
        <el-input v-model="queryParams.userName" placeholder="请输入用户名称" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="handleQuery">搜索</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="onlineList">
      <el-table-column label="会话编号" align="center" prop="token" :show-overflow-tooltip="true" />
      <el-table-column label="登录名称" align="center" prop="user.userName" :show-overflow-tooltip="true" />
      <el-table-column label="所属部门" align="center" prop="user.dept.deptName" :show-overflow-tooltip="true" />
      <el-table-column label="主机" align="center" prop="ipaddr" :show-overflow-tooltip="true" />
      <el-table-column label="浏览器" align="center" prop="browser" :show-overflow-tooltip="true" />
      <el-table-column label="操作系统" align="center" prop="os" :show-overflow-tooltip="true" />
      <el-table-column label="登录时间" align="center" prop="loginTime" width="160">
        <template v-slot:default="scope">
          <span>{{ parseTime(scope.row.loginTime) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" align="center" width="100" class-name="small-padding fixed-width">
        <template v-slot:default="scope">
          <el-button v-hasPermi="['monitor:online:forceLogout']" link type="danger" @click="handleForceLogout(scope.row)">强退</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" :total="total" @pagination="getList" />
  </div>
</template>

<script>
import { listOnline, forceLogout } from '@/api/monitor/online'

export default {
  name: 'Online',
  data() {
    return {
      loading: true,
      showSearch: true,
      total: 0,
      onlineList: [],
      queryParams: {
        pageNum: 1,
        pageSize: 10,
        ipaddr: undefined,
        userName: undefined
      }
    }
  },
  created() {
    this.getList()
  },
  methods: {
    getList() {
      this.loading = true
      listOnline(this.queryParams).then(res => {
        this.onlineList = res.data.rows
        this.total = res.data.total
        this.loading = false
      })
    },
    handleQuery() {
      this.queryParams.pageNum = 1
      this.getList()
    },
    resetQuery() {
      this.resetForm('queryForm')
      this.handleQuery()
    },
    handleForceLogout(row) {
      this.$modal.confirm('是否确认强退名称为"' + (row.user ? row.user.userName : '') + '"的用户？').then(() => {
        return forceLogout(row.token)
      }).then(() => {
        this.getList()
        this.$modal.msgSuccess('强退成功')
      })
    }
  }
}
</script>