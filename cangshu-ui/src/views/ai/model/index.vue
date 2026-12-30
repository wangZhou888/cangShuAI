<template>
  <div class="app-container">
    <el-form v-show="showSearch" ref="queryForm" :model="queryParams" :inline="true" label-width="68px">
      <el-form-item label="归属厂商" prop="vendorId">
        <el-select v-model="queryParams.vendorId" placeholder="请选择厂商" clearable style="width: 180px">
          <el-option v-for="vendor in vendorOptions" :key="vendor.id" :label="vendor.vendorName" :value="vendor.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="模型名称" prop="modelName">
        <el-input v-model="queryParams.modelName" placeholder="请输入模型名称" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="模型类型" prop="modelType">
        <el-select v-model="queryParams.modelType" placeholder="模型类型" clearable style="width: 180px">
          <el-option v-for="item in modelTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态" prop="status">
        <el-select v-model="queryParams.status" placeholder="模型状态" clearable style="width: 180px">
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
        <el-button v-hasPermi="['ai:model:add']" v-hasRole="['admin']" type="primary" plain @click="handleAdd">新增</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['ai:model:edit']" v-hasRole="['admin']" type="success" plain :disabled="single" @click="handleUpdate">修改</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['ai:model:remove']" v-hasRole="['admin']" type="danger" plain :disabled="multiple" @click="handleDelete">删除</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['ai:model:export']" type="warning" plain @click="handleExport">导出</el-button>
      </el-col>
      <right-toolbar v-model:show-search="showSearch" @query-table="getList" />
    </el-row>

    <el-table v-loading="loading" :data="modelList" @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="55" align="center" />
      <el-table-column label="模型名称" align="center" prop="modelName" :show-overflow-tooltip="true" />
      <el-table-column label="模型编码" align="center" prop="modelCode" :show-overflow-tooltip="true" />
      <el-table-column label="归属厂商" align="center" prop="vendorName" :show-overflow-tooltip="true" />
      <el-table-column label="模型类型" align="center" prop="modelType" width="120">
        <template v-slot:default="scope">
          <span>{{ modelTypeText(scope.row.modelType) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="最大上下文" align="center" prop="maxContextTokens" width="100" />
      <el-table-column label="默认温度" align="center" prop="defaultTemperature" width="80" />
      <el-table-column label="状态" align="center" width="80">
        <template v-slot:default="scope">
          <el-tag :type="scope.row.status === '1' ? 'success' : 'danger'">{{ scope.row.status === '1' ? '正常' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="创建时间" align="center" prop="createTime" width="160" />
      <el-table-column label="操作" align="center" width="150" class-name="small-padding fixed-width">
        <template v-slot:default="scope">
          <el-button v-hasPermi="['ai:model:edit']" v-hasRole="['admin']" link type="primary" @click="handleUpdate(scope.row)">修改</el-button>
          <el-button v-hasPermi="['ai:model:remove']" v-hasRole="['admin']" link type="danger" @click="handleDelete(scope.row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" :total="total" @pagination="getList" />

    <!-- 添加或修改模型对话框 -->
    <el-dialog v-model="open" :title="title" width="600px" append-to-body>
      <el-form ref="modelFormRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="归属厂商" prop="vendorId">
          <el-select v-model="form.vendorId" placeholder="请选择厂商" style="width: 100%">
            <el-option v-for="vendor in vendorOptions" :key="vendor.id" :label="vendor.vendorName" :value="vendor.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="模型名称" prop="modelName">
          <el-input v-model="form.modelName" placeholder="请输入模型对外名称" maxlength="128" />
        </el-form-item>
        <el-form-item label="模型编码" prop="modelCode">
          <el-input v-model="form.modelCode" placeholder="请输入调用参数model值，如 gpt-4o" maxlength="128" />
        </el-form-item>
        <el-form-item label="模型类型" prop="modelType">
          <el-select v-model="form.modelType" placeholder="请选择模型类型" style="width: 100%">
            <el-option v-for="item in modelTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="最大上下文" prop="maxContextTokens">
          <el-input-number v-model="form.maxContextTokens" :min="0" controls-position="right" />
        </el-form-item>
        <el-form-item label="默认温度" prop="defaultTemperature">
          <el-input-number v-model="form.defaultTemperature" :min="0" :max="2" :step="0.1" :precision="1" controls-position="right" />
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
import { listModel, getModel, addModel, updateModel, delModel } from '@/api/ai/model'
import { listVendor } from '@/api/ai/vendor'

export default {
  name: 'AiModel',
  data() {
    return {
      loading: true,
      showSearch: true,
      ids: [],
      single: true,
      multiple: true,
      total: 0,
      modelList: [],
      vendorOptions: [],
      modelTypeOptions: [
        { value: 'chat', label: '对话(chat)' },
        { value: 'completion', label: '文本生成(completion)' },
        { value: 'reasoning', label: '推理(reasoning)' },
        { value: 'embedding', label: '向量嵌入(embedding)' },
        { value: 'rerank', label: '重排序(rerank)' },
        { value: 'image', label: '图像生成(image)' },
        { value: 'video', label: '视频生成(video)' },
        { value: 'audio', label: '音频生成(audio)' },
        { value: 'tts', label: '语音合成(tts)' },
        { value: 'asr', label: '语音识别(asr)' },
        { value: 'multimodal', label: '多模态(multimodal)' },
        { value: 'ocr', label: '文字识别(ocr)' },
        { value: 'translation', label: '机器翻译(translation)' },
        { value: 'moderation', label: '内容审核(moderation)' }
      ],
      open: false,
      title: '',
      queryParams: {
        pageNum: 1,
        pageSize: 10,
        vendorId: null,
        modelName: null,
        modelType: null,
        status: null
      },
      form: {},
      rules: {
        vendorId: [{ required: true, message: '归属厂商不能为空', trigger: 'change' }],
        modelName: [{ required: true, message: '模型名称不能为空', trigger: 'blur' }],
        modelCode: [{ required: true, message: '模型编码不能为空', trigger: 'blur' }],
        modelType: [{ required: true, message: '模型类型不能为空', trigger: 'change' }]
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
      listModel(this.queryParams).then(res => {
        this.modelList = res.data.rows
        this.total = res.data.total
        this.loading = false
      })
    },
    modelTypeText(value) {
      const item = this.modelTypeOptions.find(opt => opt.value === value)
      return item ? item.label : value
    },
    getVendorOptions() {
      listVendor({ pageNum: 1, pageSize: 100 }).then(res => {
        this.vendorOptions = res.data.rows || []
      })
    },
    cancel() {
      this.open = false
      this.reset()
    },
    reset() {
      this.form = {
        id: null,
        vendorId: null,
        modelName: null,
        modelCode: null,
        modelType: null,
        maxContextTokens: 0,
        defaultTemperature: 0.7,
        status: '1',
        remark: null
      }
      this.resetForm('modelFormRef')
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
      this.title = '添加AI模型'
    },
    handleUpdate(row) {
      this.reset()
      const id = row.id || this.ids[0]
      getModel(id).then(res => {
        this.form = res.data
        this.open = true
        this.title = '修改AI模型'
      })
    },
    submitForm() {
      this.$refs.modelFormRef.validate(valid => {
        if (!valid) {
          return
        }
        if (this.form.id != null) {
          updateModel(this.form).then(() => {
            this.$modal.msgSuccess('修改成功')
            this.open = false
            this.getList()
          })
        } else {
          addModel(this.form).then(() => {
            this.$modal.msgSuccess('新增成功')
            this.open = false
            this.getList()
          })
        }
      })
    },
    handleDelete(row) {
      const ids = row.id || this.ids
      this.$modal.confirm('是否确认删除选中的AI模型数据？').then(() => {
        return delModel(ids)
      }).then(() => {
        this.getList()
        this.$modal.msgSuccess('删除成功')
      })
    },
    handleExport() {
      this.download('ai/model/export', this.queryParams, 'ai_model.xlsx')
    }
  }
}
</script>
