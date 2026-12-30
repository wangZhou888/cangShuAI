<template>
  <div class="app-container">
    <el-form v-show="showSearch" ref="queryForm" :model="queryParams" :inline="true" label-width="68px">
      <el-form-item label="字典类型">
        <el-input v-model="queryParams.dictType" disabled style="width: 180px" />
      </el-form-item>
      <el-form-item label="字典标签" prop="dictLabel">
        <el-input v-model="queryParams.dictLabel" placeholder="请输入字典标签" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="状态" prop="status">
        <el-select v-model="queryParams.status" placeholder="数据状态" clearable style="width: 180px">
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
        <el-button v-hasPermi="['system:dict:add']" type="primary" plain @click="handleAdd">新增</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['system:dict:edit']" type="success" plain :disabled="single" @click="handleUpdate">修改</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['system:dict:remove']" type="danger" plain :disabled="multiple" @click="handleDelete">删除</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['system:dict:export']" type="warning" plain @click="handleExport">导出</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="info" plain @click="close">返回</el-button>
      </el-col>
      <right-toolbar v-model:show-search="showSearch" @query-table="getList" />
    </el-row>

    <el-table v-loading="loading" :data="dataList" @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="55" align="center" />
      <el-table-column label="字典编码" align="center" prop="dictCode" width="100" />
      <el-table-column label="字典排序" align="center" prop="dictSort" width="100" />
      <el-table-column label="字典标签" align="center" :show-overflow-tooltip="true">
        <template v-slot:default="scope">
          <dict-tag :options="[scope.row]" :value="scope.row.dictValue" />
        </template>
      </el-table-column>
      <el-table-column label="字典键值" align="center" prop="dictValue" :show-overflow-tooltip="true" />
      <el-table-column label="字典类型" align="center" prop="dictType" :show-overflow-tooltip="true" />
      <el-table-column label="状态" align="center" prop="status" width="80">
        <template v-slot:default="scope">
          <dict-tag :options="dictOptions.sys_normal_disable" :value="scope.row.status" />
        </template>
      </el-table-column>
      <el-table-column label="备注" align="center" prop="remark" :show-overflow-tooltip="true" />
      <el-table-column label="创建时间" align="center" prop="createTime" width="160">
        <template v-slot:default="scope">
          <span>{{ parseTime(scope.row.createTime, '{y}-{m}-{d}') }}</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" align="center" width="160" class-name="small-padding fixed-width">
        <template v-slot:default="scope">
          <el-button v-hasPermi="['system:dict:edit']" link type="primary" @click="handleUpdate(scope.row)">修改</el-button>
          <el-button v-hasPermi="['system:dict:remove']" link type="danger" @click="handleDelete(scope.row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" :total="total" @pagination="getList" />

    <!-- 新增 / 修改字典数据 -->
    <el-dialog v-model="open" :title="title" width="500px" append-to-body>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="字典类型">
          <el-input v-model="form.dictType" disabled />
        </el-form-item>
        <el-form-item label="数据标签" prop="dictLabel">
          <el-input v-model="form.dictLabel" placeholder="请输入数据标签" />
        </el-form-item>
        <el-form-item label="数据键值" prop="dictValue">
          <el-input v-model="form.dictValue" placeholder="请输入数据键值" />
        </el-form-item>
        <el-form-item label="样式属性" prop="cssClass">
          <el-input v-model="form.cssClass" placeholder="请输入样式属性" />
        </el-form-item>
        <el-form-item label="显示排序" prop="dictSort">
          <el-input-number v-model="form.dictSort" :min="0" controls-position="right" />
        </el-form-item>
        <el-form-item label="回显样式" prop="listClass">
          <el-select v-model="form.listClass" placeholder="请选择回显样式" style="width: 100%">
            <el-option v-for="item in listClassOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio v-for="dict in dictOptions.sys_normal_disable" :key="dict.dictValue" :value="dict.dictValue">{{ dict.dictLabel }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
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
  </div>
</template>

<script>
import { listData, getData, delData, addData, updateData, getDicts } from '@/api/system/dict/data'
import { getType } from '@/api/system/dict/type'

export default {
  name: 'DictData',
  data() {
    return {
      loading: true,
      showSearch: true,
      ids: [],
      single: true,
      multiple: true,
      total: 0,
      dataList: [],
      title: '',
      open: false,
      defaultDictType: '',
      dictOptions: {},
      listClassOptions: [
        { value: '', label: '默认' },
        { value: 'primary', label: '主要' },
        { value: 'success', label: '成功' },
        { value: 'info', label: '信息' },
        { value: 'warning', label: '警告' },
        { value: 'danger', label: '危险' }
      ],
      queryParams: {
        pageNum: 1,
        pageSize: 10,
        dictType: null,
        dictLabel: null,
        status: null
      },
      form: {},
      rules: {
        dictLabel: [{ required: true, message: '数据标签不能为空', trigger: 'blur' }],
        dictValue: [{ required: true, message: '数据键值不能为空', trigger: 'blur' }],
        dictSort: [{ required: true, message: '数据顺序不能为空', trigger: 'blur' }]
      }
    }
  },
  created() {
    const dictId = this.$route.params && this.$route.params.dictId
    this.getType(dictId)
    getDicts('sys_normal_disable').then(res => {
      this.dictOptions['sys_normal_disable'] = res.data
    })
  },
  methods: {
    getType(dictId) {
      getType(dictId).then(res => {
        this.queryParams.dictType = res.data.dictType
        this.defaultDictType = res.data.dictType
        this.getList()
      })
    },
    getList() {
      this.loading = true
      listData(this.queryParams).then(res => {
        this.dataList = res.data.rows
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
    handleSelectionChange(selection) {
      this.ids = selection.map(item => item.dictCode)
      this.single = selection.length !== 1
      this.multiple = !selection.length
    },
    handleAdd() {
      this.reset()
      this.form = { dictType: this.queryParams.dictType, listClass: '', status: '0', dictSort: 0 }
      this.open = true
      this.title = '新增字典数据'
    },
    handleUpdate(row) {
      this.reset()
      const dictCode = row ? row.dictCode : this.ids[0]
      getData(dictCode).then(res => {
        this.form = res.data
        this.open = true
        this.title = '修改字典数据'
      })
    },
    submitForm() {
      const formRef = this.$refs.formRef
      formRef.validate(valid => {
        if (!valid) {
          return
        }
        const action = this.form.dictCode ? updateData : addData
        action(this.form).then(() => {
          this.$modal.msgSuccess(this.form.dictCode ? '修改成功' : '新增成功')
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
      const dictCodes = row ? [row.dictCode] : this.ids
      this.$modal.confirm('是否确认删除字典编码为"' + dictCodes + '"的数据项？').then(() => {
        return delData(dictCodes.join(','))
      }).then(() => {
        this.getList()
        this.$modal.msgSuccess('删除成功')
      })
    },
    handleExport() {
      this.download('system/dict/data/export', this.queryParams, 'dict_data.xlsx')
    },
    close() {
      this.$router.push('/system/dict')
    }
  }
}
</script>