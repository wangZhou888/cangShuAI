<template>
  <div class="app-container">
    <el-form v-show="showSearch" ref="queryForm" :model="queryParams" :inline="true" label-width="68px">
      <el-form-item label="系统模块" prop="title">
        <el-input v-model="queryParams.title" placeholder="请输入系统模块" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="操作人员" prop="operName">
        <el-input v-model="queryParams.operName" placeholder="请输入操作人员" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="类型" prop="businessType">
        <el-select v-model="queryParams.businessType" placeholder="操作类型" clearable style="width: 180px">
          <el-option v-for="dict in dictOptions.sys_oper_type" :key="dict.dictValue" :label="dict.dictLabel" :value="dict.dictValue" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态" prop="status">
        <el-select v-model="queryParams.status" placeholder="操作状态" clearable style="width: 180px">
          <el-option v-for="dict in dictOptions.sys_common_status" :key="dict.dictValue" :label="dict.dictLabel" :value="dict.dictValue" />
        </el-select>
      </el-form-item>
      <el-form-item label="操作时间">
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
        <el-button v-hasPermi="['monitor:operlog:remove']" type="danger" plain :disabled="multiple" @click="handleDelete">删除</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['monitor:operlog:remove']" type="danger" plain @click="handleClean">清空</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['monitor:operlog:export']" type="warning" plain @click="handleExport">导出</el-button>
      </el-col>
      <right-toolbar v-model:show-search="showSearch" @query-table="getList" />
    </el-row>

    <el-table v-loading="loading" :data="operLogList" @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="55" align="center" />
      <el-table-column label="日志编号" align="center" prop="operId" width="100" />
      <el-table-column label="操作模块" align="center" prop="title" :show-overflow-tooltip="true" />
      <el-table-column label="操作类型" align="center" width="100">
        <template v-slot:default="scope">
          <dict-tag :options="dictOptions.sys_oper_type" :value="scope.row.businessType" />
        </template>
      </el-table-column>
      <el-table-column label="操作人员" align="center" prop="operName" width="110" :show-overflow-tooltip="true" />
      <el-table-column label="操作地址" align="center" prop="operIp" width="130" :show-overflow-tooltip="true" />
      <el-table-column label="操作地点" align="center" prop="operLocation" :show-overflow-tooltip="true" />
      <el-table-column label="操作状态" align="center" width="100">
        <template v-slot:default="scope">
          <dict-tag :options="dictOptions.sys_common_status" :value="scope.row.status" />
        </template>
      </el-table-column>
      <el-table-column label="操作日期" align="center" prop="operTime" width="160">
        <template v-slot:default="scope">
          <span>{{ parseTime(scope.row.operTime) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="消耗时间" align="center" prop="costTime" width="100">
        <template v-slot:default="scope">
          <span>{{ scope.row.costTime }}毫秒</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" align="center" width="120" class-name="small-padding fixed-width">
        <template v-slot:default="scope">
          <el-button v-hasPermi="['monitor:operlog:query']" link type="primary" @click="handleView(scope.row)">详细</el-button>
          <el-button v-hasPermi="['monitor:operlog:remove']" link type="danger" @click="handleDelete(scope.row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" :total="total" @pagination="getList" />

    <!-- 操作日志详情 -->
    <el-dialog v-model="open" title="操作日志详细" width="760px" append-to-body>
      <el-form :model="form" label-width="90px">
        <el-row>
          <el-col :span="12">
            <el-form-item label="操作模块">{{ form.title }} / {{ typeFormat(form) }}</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="登录信息">{{ form.operName }} / {{ form.operIp }} / {{ form.operLocation }}</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="请求地址">{{ form.operUrl }}</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="请求方式">{{ form.requestMethod }}</el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="操作方法">{{ form.method }}</el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="请求参数">
              <el-input v-model="form.operParam" type="textarea" :rows="4" readonly />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="返回参数">
              <el-input v-model="form.jsonResult" type="textarea" :rows="4" readonly />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="操作状态">{{ form.status === 0 ? '正常' : '异常' }}</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="消耗时间">{{ form.costTime }} 毫秒</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="操作时间">{{ parseTime(form.operTime) }}</el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item v-if="form.status === 1" label="异常信息">
              <el-input v-model="form.errorMsg" type="textarea" :rows="4" readonly />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template v-slot:footer>
        <div class="dialog-footer">
          <el-button @click="open = false">关 闭</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script>
import { listOperlog, delOperlog, cleanOperlog } from '@/api/monitor/operlog'
import { getDicts } from '@/api/system/dict/data'

export default {
  name: 'Operlog',
  data() {
    return {
      loading: true,
      showSearch: true,
      ids: [],
      multiple: true,
      total: 0,
      operLogList: [],
      open: false,
      dateRange: [],
      dictOptions: {},
      form: {},
      queryParams: {
        pageNum: 1,
        pageSize: 10,
        title: null,
        operName: null,
        businessType: null,
        status: null
      }
    }
  },
  created() {
    this.getList()
    this.loadDicts('sys_oper_type')
    this.loadDicts('sys_common_status')
  },
  methods: {
    loadDicts(type) {
      getDicts(type).then(res => {
        this.dictOptions[type] = res.data
      })
    },
    getList() {
      this.loading = true
      listOperlog(this.addDateRange(this.queryParams, this.dateRange)).then(res => {
        this.operLogList = res.data.rows
        this.total = res.data.total
        this.loading = false
      })
    },
    typeFormat(row) {
      const dict = (this.dictOptions.sys_oper_type || []).find(item => item.dictValue === String(row.businessType))
      return dict ? dict.dictLabel : ''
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
      this.ids = selection.map(item => item.operId)
      this.multiple = !selection.length
    },
    handleView(row) {
      this.form = row
      this.open = true
    },
    handleDelete(row) {
      const operIds = row ? [row.operId] : this.ids
      this.$modal.confirm('是否确认删除日志编号为"' + operIds + '"的数据项？').then(() => {
        return delOperlog(operIds.join(','))
      }).then(() => {
        this.getList()
        this.$modal.msgSuccess('删除成功')
      })
    },
    handleClean() {
      this.$modal.confirm('是否确认清空所有操作日志数据项？').then(() => {
        return cleanOperlog()
      }).then(() => {
        this.getList()
        this.$modal.msgSuccess('清空成功')
      })
    },
    handleExport() {
      this.download('monitor/operlog/export', this.addDateRange(this.queryParams, this.dateRange), 'oper_log.xlsx')
    }
  }
}
</script>