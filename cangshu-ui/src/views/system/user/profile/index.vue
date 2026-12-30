<template>
  <div class="app-container">
    <el-row :gutter="20">
      <el-col :span="6" :xs="24">
        <el-card class="box-card">
          <template v-slot:header>
            <div class="clearfix">
              <span>个人信息</span>
            </div>
          </template>
          <div class="text-center">
            <div class="user-info-head">
              <el-upload
                class="avatar-uploader"
                :show-file-list="false"
                :http-request="uploadAvatarFile"
                accept="image/*"
              >
                <img :src="avatarUrl" class="avatar" alt="头像" />
                <div class="avatar-mask">
                  <el-icon><Plus /></el-icon>
                </div>
              </el-upload>
            </div>
            <div class="user-name">{{ user.userName }}</div>
          </div>
          <ul class="list-group">
            <li class="list-group-item">
              <span class="label">用户昵称</span><span class="value">{{ user.nickName }}</span>
            </li>
            <li class="list-group-item">
              <span class="label">手机号码</span><span class="value">{{ user.phonenumber }}</span>
            </li>
            <li class="list-group-item">
              <span class="label">用户邮箱</span><span class="value">{{ user.email }}</span>
            </li>
            <li class="list-group-item">
              <span class="label">所属角色</span><span class="value">{{ roleGroup }}</span>
            </li>
            <li class="list-group-item">
              <span class="label">所属岗位</span><span class="value">{{ postGroup }}</span>
            </li>
            <li class="list-group-item">
              <span class="label">创建日期</span><span class="value">{{ parseTime(user.createTime, '{y}-{m}-{d}') }}</span>
            </li>
          </ul>
        </el-card>
      </el-col>
      <el-col :span="18" :xs="24">
        <el-card>
          <template v-slot:header>
            <div class="clearfix">
              <span>基本资料</span>
            </div>
          </template>
          <el-tabs v-model="activeTab">
            <el-tab-pane label="基本资料" name="userinfo">
              <el-form ref="userFormRef" :model="user" :rules="userRules" label-width="80px">
                <el-form-item label="用户昵称" prop="nickName">
                  <el-input v-model="user.nickName" maxlength="30" />
                </el-form-item>
                <el-form-item label="手机号码" prop="phonenumber">
                  <el-input v-model="user.phonenumber" maxlength="11" />
                </el-form-item>
                <el-form-item label="邮箱" prop="email">
                  <el-input v-model="user.email" maxlength="50" />
                </el-form-item>
                <el-form-item label="性别">
                  <el-radio-group v-model="user.sex">
                    <el-radio value="0">男</el-radio>
                    <el-radio value="1">女</el-radio>
                  </el-radio-group>
                </el-form-item>
                <el-form-item>
                  <el-button type="primary" @click="submitUser">保存</el-button>
                </el-form-item>
              </el-form>
            </el-tab-pane>
            <el-tab-pane label="修改密码" name="resetPwd">
              <el-form ref="pwdFormRef" :model="pwdForm" :rules="pwdRules" label-width="80px">
                <el-form-item label="旧密码" prop="oldPassword">
                  <el-input v-model="pwdForm.oldPassword" type="password" placeholder="请输入旧密码" show-password />
                </el-form-item>
                <el-form-item label="新密码" prop="newPassword">
                  <el-input v-model="pwdForm.newPassword" type="password" placeholder="请输入新密码" show-password />
                </el-form-item>
                <el-form-item label="确认密码" prop="confirmPassword">
                  <el-input v-model="pwdForm.confirmPassword" type="password" placeholder="请确认新密码" show-password />
                </el-form-item>
                <el-form-item>
                  <el-button type="primary" @click="submitPwd">保存</el-button>
                </el-form-item>
              </el-form>
            </el-tab-pane>
          </el-tabs>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script>
import { getUserProfile, updateUserProfile, updateUserPwd, uploadAvatar } from '@/api/system/user'
import { useUserStore } from '@/store/modules/user'
import defaultAvatar from '@/assets/images/profile.svg'

export default {
  name: 'Profile',
  data() {
    return {
      activeTab: 'userinfo',
      user: {},
      roleGroup: '',
      postGroup: '',
      pwdForm: {},
      userRules: {
        nickName: [{ required: true, message: '用户昵称不能为空', trigger: 'blur' }],
        email: [{ type: 'email', message: '请输入正确的邮箱地址', trigger: 'blur' }],
        phonenumber: [{ pattern: /^1[3-9]\d{9}$/, message: '请输入正确的手机号码', trigger: 'blur' }]
      }
    }
  },
  computed: {
    avatarUrl() {
      const avatar = this.user.avatar
      if (!avatar) {
        return defaultAvatar
      }
      return avatar.startsWith('http') ? avatar : avatar
    },
    pwdRules() {
      return {
        oldPassword: [{ required: true, message: '旧密码不能为空', trigger: 'blur' }],
        newPassword: [
          { required: true, message: '新密码不能为空', trigger: 'blur' },
          { min: 5, max: 20, message: '密码长度必须介于 5 和 20 之间', trigger: 'blur' }
        ],
        confirmPassword: [
          { required: true, message: '确认密码不能为空', trigger: 'blur' },
          { validator: (rule, value, callback) => {
              if (value !== this.pwdForm.newPassword) {
                callback(new Error('两次输入的密码不一致'))
              } else {
                callback()
              }
            }, trigger: 'blur' }
        ]
      }
    }
  },
  created() {
    this.getUser()
  },
  methods: {
    getUser() {
      getUserProfile().then(res => {
        this.user = res.data.user
        this.roleGroup = res.data.roleGroup
        this.postGroup = res.data.postGroup
      })
    },
    submitUser() {
      const userFormRef = this.$refs.userFormRef
      userFormRef.validate(valid => {
        if (!valid) {
          return
        }
        updateUserProfile(this.user).then(() => {
          const userStore = useUserStore()
          userStore.nickName = this.user.nickName
          userStore.avatar = this.user.avatar
          this.$modal.msgSuccess('修改成功')
          this.getUser()
        })
      })
    },
    submitPwd() {
      const pwdFormRef = this.$refs.pwdFormRef
      pwdFormRef.validate(valid => {
        if (!valid) {
          return
        }
        updateUserPwd(this.pwdForm.oldPassword, this.pwdForm.newPassword).then(() => {
          this.$modal.msgSuccess('修改成功')
          this.pwdForm = {}
        })
      })
    },
    uploadAvatarFile(options) {
      const formData = new FormData()
      formData.append('avatarfile', options.file)
      uploadAvatar(formData).then(res => {
        this.user.avatar = res.data.imgUrl
        const userStore = useUserStore()
        userStore.avatar = res.data.imgUrl
        this.$modal.msgSuccess('上传成功')
        this.getUser()
      })
    }
  }
}
</script>

<style scoped>
.user-info-head {
  position: relative;
  display: inline-block;
  height: 120px;
}

.avatar-uploader {
  position: relative;
  display: inline-block;
  cursor: pointer;
}

.avatar {
  width: 120px;
  height: 120px;
  border-radius: 50%;
  object-fit: cover;
}

.avatar-mask {
  position: absolute;
  top: 0;
  left: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 120px;
  height: 120px;
  color: #fff;
  background: rgb(0 0 0 / 45%);
  border-radius: 50%;
  opacity: 0;
  transition: opacity 0.2s;
}

.avatar-uploader:hover .avatar-mask {
  opacity: 1;
}

.user-name {
  margin-top: 8px;
  font-size: 16px;
  font-weight: 600;
}

.list-group {
  margin: 20px 0 0;
  padding: 0;
  list-style: none;
}

.list-group-item {
  display: flex;
  justify-content: space-between;
  padding: 10px 0;
  font-size: 14px;
  border-bottom: 1px solid #ebeef5;
}

.list-group-item .label {
  color: #909399;
}

.list-group-item .value {
  color: #303133;
}
</style>