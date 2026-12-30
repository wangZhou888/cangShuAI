<template>
  <div class="app-container">
    <h4 class="user-info-title">
      <el-icon class="mr8"><User /></el-icon>用户信息
    </h4>
    <el-descriptions :column="2" border>
      <el-descriptions-item label="用户昵称">{{ user.nickName }}</el-descriptions-item>
      <el-descriptions-item label="登录账号">{{ user.userName }}</el-descriptions-item>
    </el-descriptions>

    <h4 class="user-info-title">
      <el-icon class="mr8"><Key /></el-icon>分配角色
    </h4>
    <el-table ref="tableRef" v-loading="loading" :data="roles" @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="55" align="center" />
      <el-table-column label="角色编号" align="center" prop="roleId" width="120" />
      <el-table-column label="角色名称" align="center" prop="roleName" :show-overflow-tooltip="true" />
      <el-table-column label="权限字符" align="center" prop="roleKey" :show-overflow-tooltip="true" />
      <el-table-column label="创建时间" align="center" prop="createTime" width="180">
        <template v-slot:default="scope">
          <span>{{ parseTime(scope.row.createTime) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="已授权" align="center" width="100">
        <template v-slot:default="scope">
          <el-tag v-if="scope.row.flag === 'true'" type="success">已授权</el-tag>
          <el-tag v-else type="info">未授权</el-tag>
        </template>
      </el-table-column>
    </el-table>

    <div class="page-footer">
      <el-button type="primary" @click="submitForm">提 交</el-button>
      <el-button @click="close">返 回</el-button>
    </div>
  </div>
</template>

<script>
import { getAuthRole, updateAuthRole } from '@/api/system/user'

export default {
  name: 'AuthRole',
  data() {
    return {
      loading: true,
      userId: undefined,
      user: {},
      roles: [],
      roleIds: []
    }
  },
  created() {
    this.userId = this.$route.params && this.$route.params.userId
    if (this.userId) {
      this.getUserAuthRole()
    }
  },
  methods: {
    getUserAuthRole() {
      this.loading = true
      getAuthRole(this.userId).then(res => {
        this.user = res.data.user
        this.roles = res.data.roles
        this.$nextTick(() => {
          this.roles.forEach(row => {
            if (row.flag === 'true') {
              this.$refs.tableRef.toggleRowSelection(row, true)
            }
          })
        })
        this.loading = false
      })
    },
    handleSelectionChange(selection) {
      this.roleIds = selection.map(item => item.roleId)
    },
    submitForm() {
      this.$modal.confirm('确认要分配角色吗？').then(() => {
        return updateAuthRole({ userId: this.userId, roleIds: this.roleIds })
      }).then(() => {
        this.$modal.msgSuccess('授权成功')
        this.close()
      })
    },
    close() {
      this.$router.push('/system/user')
    }
  }
}
</script>

<style scoped>
.user-info-title {
  display: flex;
  align-items: center;
  margin: 0 0 12px;
  font-size: 15px;
  font-weight: 600;
}

.page-footer {
  margin-top: 20px;
  text-align: center;
}
</style>