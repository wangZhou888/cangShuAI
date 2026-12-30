<template>
  <div class="app-container">
    <el-form v-show="showSearch" ref="queryForm" :model="queryParams" :inline="true" label-width="68px">
      <el-form-item label="厂商名称" prop="vendorName">
        <el-input v-model="queryParams.vendorName" placeholder="请输入厂商名称" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="厂商编码" prop="vendorCode">
        <el-input v-model="queryParams.vendorCode" placeholder="请输入厂商编码" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="状态" prop="status">
        <el-select v-model="queryParams.status" placeholder="厂商状态" clearable style="width: 180px">
          <el-option label="正常" value="1" />
          <el-option label="停用" value="0" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="handleQuery">搜索</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button v-hasPermi="['ai:vendor:add']" v-hasRole="['admin']" type="primary" plain @click="handleAdd">新增</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['ai:vendor:edit']" v-hasRole="['admin']" type="success" plain :disabled="single" @click="handleUpdate">修改</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['ai:vendor:remove']" v-hasRole="['admin']" type="danger" plain :disabled="multiple" @click="handleDelete">删除</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['ai:vendor:export']" type="warning" plain @click="handleExport">导出</el-button>
      </el-col>
      <right-toolbar v-model:show-search="showSearch" @query-table="getList" />
    </el-row>

    <el-table v-loading="loading" :data="vendorList" @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="55" align="center" />
      <el-table-column label="厂商名称" align="center" prop="vendorName" :show-overflow-tooltip="true" />
      <el-table-column label="厂商编码" align="center" prop="vendorCode" :show-overflow-tooltip="true" />
      <el-table-column label="接口基础地址" align="center" prop="baseUrl" :show-overflow-tooltip="true" />
      <el-table-column label="支持类型" align="center" prop="supportType" :show-overflow-tooltip="true" />
      <el-table-column label="状态" align="center" width="80">
        <template v-slot:default="scope">
          <el-tag :type="scope.row.status === '1' ? 'success' : 'danger'">{{ scope.row.status === '1' ? '正常' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="创建时间" align="center" prop="createTime" width="160" />
      <el-table-column label="操作" align="center" width="150" class-name="small-padding fixed-width">
        <template v-slot:default="scope">
          <el-button v-hasPermi="['ai:vendor:edit']" v-hasRole="['admin']" link type="primary" @click="handleUpdate(scope.row)">修改</el-button>
          <el-button v-hasPermi="['ai:vendor:remove']" v-hasRole="['admin']" link type="danger" @click="handleDelete(scope.row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" :total="total" @pagination="getList" />

    <!-- 添加或修改厂商对话框 -->
    <el-dialog v-model="open" :title="title" width="600px" append-to-body>
      <el-form ref="vendorFormRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="厂商名称" prop="vendorName">
          <el-input v-model="form.vendorName" placeholder="请输入厂商名称" maxlength="64" />
        </el-form-item>
        <el-form-item label="厂商编码" prop="vendorCode">
          <el-input v-model="form.vendorCode" placeholder="请输入厂商唯一编码，如 openai、deepseek" maxlength="64" />
        </el-form-item>
        <el-form-item label="接口基础地址" prop="baseUrl">
          <el-input v-model="form.baseUrl" placeholder="如 https://api.openai.com/v1" maxlength="255" />
        </el-form-item>
        <el-form-item label="支持类型" prop="supportType">
          <el-input v-model="form.supportType" placeholder="如 chat,embedding,image，多个以逗号分隔" maxlength="128" />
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
import { listVendor, getVendor, addVendor, updateVendor, delVendor } from '@/api/ai/vendor'

export default {
  name: 'AiVendor',
  data() {
    return {
      loading: true,
      showSearch: true,
      ids: [],
      single: true,
      multiple: true,
      total: 0,
      vendorList: [],
      open: false,
      title: '',
      queryParams: {
        pageNum: 1,
        pageSize: 10,
        vendorName: null,
        vendorCode: null,
        status: null
      },
      form: {},
      rules: {
        vendorName: [{ required: true, message: '厂商名称不能为空', trigger: 'blur' }],
        vendorCode: [{ required: true, message: '厂商编码不能为空', trigger: 'blur' }],
        baseUrl: [{ required: true, message: '接口基础地址不能为空', trigger: 'blur' }]
      }
    }
  },
  created() {
    this.getList()
  },
  methods: {
    getList() {
      this.loading = true
      listVendor(this.queryParams).then(res => {
        this.vendorList = res.data.rows
        this.total = res.data.total
        this.loading = false
      })
    },
    cancel() {
      this.open = false
      this.reset()
    },
    reset() {
      this.form = {
        id: null,
        vendorName: null,
        vendorCode: null,
        baseUrl: null,
        supportType: null,
        status: '1',
        remark: null
      }
      this.resetForm('vendorFormRef')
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
      this.title = '添加AI厂商'
    },
    handleUpdate(row) {
      this.reset()
      const id = row.id || this.ids[0]
      getVendor(id).then(res => {
        this.form = res.data
        this.open = true
        this.title = '修改AI厂商'
      })
    },
    submitForm() {
      this.$refs.vendorFormRef.validate(valid => {
        if (!valid) {
          return
        }
        if (this.form.id != null) {
          updateVendor(this.form).then(() => {
            this.$modal.msgSuccess('修改成功')
            this.open = false
            this.getList()
          })
        } else {
          addVendor(this.form).then(() => {
            this.$modal.msgSuccess('新增成功')
            this.open = false
            this.getList()
          })
        }
      })
    },
    handleDelete(row) {
      const ids = row.id || this.ids
      this.$modal.confirm('是否确认删除选中的AI厂商数据？').then(() => {
        return delVendor(ids)
      }).then(() => {
        this.getList()
        this.$modal.msgSuccess('删除成功')
      })
    },
    handleExport() {
      this.download('ai/vendor/export', this.queryParams, 'ai_vendor.xlsx')
    }
  }
}
</script>
