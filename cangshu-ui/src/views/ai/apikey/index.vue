<template>
  <div class="app-container">
    <el-form v-show="showSearch" ref="queryForm" :model="queryParams" :inline="true" label-width="68px">
      <el-form-item label="所属厂商" prop="vendorId">
        <el-select v-model="queryParams.vendorId" placeholder="请选择厂商" clearable style="width: 180px">
          <el-option v-for="vendor in vendorOptions" :key="vendor.id" :label="vendor.vendorName" :value="vendor.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="密钥别名" prop="keyAlias">
        <el-input v-model="queryParams.keyAlias" placeholder="请输入密钥别名" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="状态" prop="status">
        <el-select v-model="queryParams.status" placeholder="密钥状态" clearable style="width: 180px">
          <el-option label="正常" value="1" />
          <el-option label="停用" value="0" />
          <el-option label="熔断禁用" value="2" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="handleQuery">搜索</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button v-hasPermi="['ai:apikey:add']" type="primary" plain @click="handleAdd">新增</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['ai:apikey:edit']" type="success" plain :disabled="single" @click="handleUpdate">修改</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['ai:apikey:remove']" type="danger" plain :disabled="multiple" @click="handleDelete">删除</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['ai:apikey:export']" type="warning" plain @click="handleExport">导出</el-button>
      </el-col>
      <right-toolbar v-model:show-search="showSearch" @query-table="getList" />
    </el-row>

    <el-table v-loading="loading" :data="apiKeyList" @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="55" align="center" />
      <el-table-column label="密钥别名" align="center" prop="keyAlias" :show-overflow-tooltip="true" />
      <el-table-column label="所属厂商" align="center" prop="vendorName" width="120" />
      <el-table-column label="负载权重" align="center" prop="weight" width="90" />
      <el-table-column label="最大速率" align="center" prop="maxRate" width="90" />
      <el-table-column label="过期时间" align="center" prop="expireTime" width="160" />
      <el-table-column label="状态" align="center" width="90">
        <template v-slot:default="scope">
          <el-tag :type="statusTag(scope.row.status)">{{ statusText(scope.row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="创建时间" align="center" prop="createTime" width="160" />
      <el-table-column label="操作" align="center" width="150" class-name="small-padding fixed-width">
        <template v-slot:default="scope">
          <el-button v-hasPermi="['ai:apikey:edit']" link type="primary" @click="handleUpdate(scope.row)">修改</el-button>
          <el-button v-hasPermi="['ai:apikey:remove']" link type="danger" @click="handleDelete(scope.row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" :total="total" @pagination="getList" />

    <!-- 添加或修改密钥对话框 -->
    <el-dialog v-model="open" :title="title" width="600px" append-to-body>
      <el-form ref="apiKeyFormRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="所属厂商" prop="vendorId">
          <el-select v-model="form.vendorId" placeholder="请选择厂商" style="width: 100%" @change="handleFormVendorChange">
            <el-option v-for="vendor in vendorOptions" :key="vendor.id" :label="vendor.vendorName" :value="vendor.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="绑定模型" prop="bindModelId">
          <el-select v-model="form.bindModelId" placeholder="不绑定指定模型可为空" clearable style="width: 100%">
            <el-option v-for="model in formModelOptions" :key="model.id" :label="model.modelName" :value="model.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="密钥别名" prop="keyAlias">
          <el-input v-model="form.keyAlias" placeholder="请输入密钥别名" maxlength="128" />
        </el-form-item>
        <el-form-item label="密钥内容" prop="keyValue">
          <el-input v-model="form.keyValue" type="textarea" :rows="2" :placeholder="form.id ? '留空表示不变更原密钥；如需替换请输入新的 API Key 原文' : '请输入 API Key 原文，保存时将自动加密入库'" maxlength="1024" />
        </el-form-item>
        <el-form-item label="负载权重" prop="weight">
          <el-input-number v-model="form.weight" :min="0" :max="1000" controls-position="right" />
        </el-form-item>
        <el-form-item label="每秒最大速率" prop="maxRate">
          <el-input-number v-model="form.maxRate" :min="0" controls-position="right" />
        </el-form-item>
        <el-form-item label="熔断阈值" prop="failThreshold">
          <el-input-number v-model="form.failThreshold" :min="1" controls-position="right" />
        </el-form-item>
        <el-form-item label="熔断冷却(秒)" prop="failTimeout">
          <el-input-number v-model="form.failTimeout" :min="1" controls-position="right" />
        </el-form-item>
        <el-form-item label="过期时间" prop="expireTime">
          <el-date-picker v-model="form.expireTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="请选择过期时间" style="width: 100%" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio value="1">正常</el-radio>
            <el-radio value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="form.remark" type="textarea" placeholder="请输入内容" />
        </el-form-item>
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
import { listApiKey, getApiKey, addApiKey, updateApiKey, delApiKey } from '@/api/ai/apikey'
import { optionselectVendor } from '@/api/ai/vendor'
import { optionselectModel } from '@/api/ai/model'

export default {
  name: 'AiApiKey',
  data() {
    return {
      loading: true,
      showSearch: true,
      ids: [],
      single: true,
      multiple: true,
      total: 0,
      apiKeyList: [],
      vendorOptions: [],
      formModelOptions: [],
      open: false,
      title: '',
      queryParams: {
        pageNum: 1,
        pageSize: 10,
        vendorId: null,
        keyAlias: null,
        status: null
      },
      form: {}
    }
  },
  computed: {
    rules() {
      return {
        vendorId: [{ required: true, message: '所属厂商不能为空', trigger: 'change' }],
        keyAlias: [{ required: true, message: '密钥别名不能为空', trigger: 'blur' }],
        // 编辑时密钥内容留空表示不变更原密钥，仅新增时必填
        keyValue: this.form.id == null ? [{ required: true, message: '密钥内容不能为空', trigger: 'blur' }] : []
      }
    }
  },
  created() {
    this.getList()
    this.getVendorOptions()
  },
  methods: {
    getList() {
      this.loading = true
      listApiKey(this.queryParams).then(res => {
        this.apiKeyList = res.data.rows
        this.total = res.data.total
        this.loading = false
      })
    },
    getVendorOptions() {
      optionselectVendor().then(res => {
        this.vendorOptions = res.data || []
      })
    },
    statusText(status) {
      return { '0': '停用', '1': '正常', '2': '熔断禁用' }[status] || status
    },
    statusTag(status) {
      return { '0': 'info', '1': 'success', '2': 'danger' }[status] || 'info'
    },
    handleFormVendorChange(vendorId) {
      this.form.bindModelId = null
      this.formModelOptions = []
      if (vendorId) {
        optionselectModel({ vendorId }).then(res => {
          this.formModelOptions = res.data || []
        })
      }
    },
    cancel() {
      this.open = false
      this.reset()
    },
    reset() {
      this.form = {
        id: null,
        vendorId: null,
        bindModelId: null,
        keyAlias: null,
        keyValue: null,
        weight: 100,
        maxRate: 0,
        failThreshold: 5,
        failTimeout: 60,
        expireTime: null,
        status: '1',
        remark: null
      }
      this.formModelOptions = []
      this.resetForm('apiKeyFormRef')
    },
    handleQuery() {
      this.queryParams.pageNum = 1
      this.getList()
    },
    resetQuery() {
      this.resetForm('queryForm')
      this.handleQuery()
    },
    handleSelectionChange(selection) {
      this.ids = selection.map(item => item.id)
      this.single = selection.length !== 1
      this.multiple = !selection.length
    },
    handleAdd() {
      this.reset()
      this.open = true
      this.title = '添加API密钥'
    },
    handleUpdate(row) {
      this.reset()
      const id = row.id || this.ids[0]
      getApiKey(id).then(res => {
        this.form = res.data
        if (this.form.vendorId) {
          optionselectModel({ vendorId: this.form.vendorId }).then(r => {
            this.formModelOptions = r.data || []
          })
        }
        this.open = true
        this.title = '修改API密钥'
      })
    },
    submitForm() {
      this.$refs.apiKeyFormRef.validate(valid => {
        if (!valid) {
          return
        }
        if (this.form.id != null) {
          updateApiKey(this.form).then(() => {
            this.$modal.msgSuccess('修改成功')
            this.open = false
            this.getList()
          })
        } else {
          addApiKey(this.form).then(() => {
            this.$modal.msgSuccess('新增成功')
            this.open = false
            this.getList()
          })
        }
      })
    },
    handleDelete(row) {
      const ids = row.id || this.ids
      this.$modal.confirm('是否确认删除选中的API密钥数据？').then(() => {
        return delApiKey(ids)
      }).then(() => {
        this.getList()
        this.$modal.msgSuccess('删除成功')
      })
    },
    handleExport() {
      this.download('ai/apikey/export', this.queryParams, 'ai_api_key.xlsx')
    }
  }
}
</script>
