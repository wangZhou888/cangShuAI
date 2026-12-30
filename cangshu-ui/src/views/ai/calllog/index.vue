<template>
  <div class="app-container">
    <el-form v-show="showSearch" ref="queryForm" :model="queryParams" :inline="true" label-width="68px">
      <el-form-item label="所属厂商" prop="vendorId">
        <el-select v-model="queryParams.vendorId" placeholder="请选择厂商" clearable style="width: 160px">
          <el-option v-for="vendor in vendorOptions" :key="vendor.id" :label="vendor.vendorName" :value="vendor.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="链路ID" prop="requestId">
        <el-input v-model="queryParams.requestId" placeholder="请输入traceId" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="状态" prop="status">
        <el-select v-model="queryParams.status" placeholder="调用状态" clearable style="width: 150px">
          <el-option label="成功" :value="1" />
          <el-option label="失败" :value="0" />
        </el-select>
      </el-form-item>
      <el-form-item label="调用时间">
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
        <el-button v-hasPermi="['ai:calllog:remove']" type="danger" plain :disabled="multiple" @click="handleDelete">删除</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['ai:calllog:remove']" type="danger" plain @click="handleClean">清空</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['ai:calllog:export']" type="warning" plain @click="handleExport">导出</el-button>
      </el-col>
      <right-toolbar v-model:show-search="showSearch" @query-table="getList" />
    </el-row>

    <el-table v-loading="loading" :data="logList" @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="55" align="center" />
      <el-table-column label="链路ID" align="center" prop="requestId" min-width="180" :show-overflow-tooltip="true" />
      <el-table-column label="操作用户" align="center" prop="userId" width="90" />
      <el-table-column label="厂商" align="center" prop="vendorName" width="110" />
      <el-table-column label="输入token" align="center" prop="promptTokens" width="90" />
      <el-table-column label="输出token" align="center" prop="completionTokens" width="90" />
      <el-table-column label="总token" align="center" prop="totalTokens" width="80" />
      <el-table-column label="耗时" align="center" width="90">
        <template v-slot:default="scope">
          <span>{{ scope.row.costTime }}毫秒</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" align="center" width="80">
        <template v-slot:default="scope">
          <el-tag :type="scope.row.status === 1 ? 'success' : 'danger'">{{ scope.row.status === 1 ? '成功' : '失败' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="调用时间" align="center" prop="createTime" width="160" />
      <el-table-column label="操作" align="center" width="150" class-name="small-padding fixed-width">
        <template v-slot:default="scope">
          <el-button v-hasPermi="['ai:calllog:query']" link type="primary" @click="handleView(scope.row)">详细</el-button>
          <el-button v-hasPermi="['ai:calllog:remove']" link type="danger" @click="handleDelete(scope.row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" :total="total" @pagination="getList" />

    <!-- 调用日志详情 -->
    <el-dialog v-model="open" title="AI调用日志详细" width="760px" append-to-body>
      <el-form :model="form" label-width="100px">
        <el-row>
          <el-col :span="12">
            <el-form-item label="链路ID">{{ form.requestId }}</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="操作用户">{{ form.userId }}</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="厂商/模型">{{ form.vendorName }} / {{ form.modelId }}</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="调用状态">{{ form.status === 1 ? '成功' : '失败' }}</el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="输入token">{{ form.promptTokens }}</el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="输出token">{{ form.completionTokens }}</el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="总token">{{ form.totalTokens }}</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="耗时">{{ form.costTime }} 毫秒</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="调用时间">{{ form.createTime }}</el-form-item>
          </el-col>
          <el-col v-if="form.errorMsg" :span="24">
            <el-form-item label="报错信息">
              <el-input v-model="form.errorMsg" type="textarea" :rows="3" readonly />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="请求体">
              <el-input v-model="form.reqBody" type="textarea" :rows="5" readonly />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="响应体">
              <el-input v-model="form.respBody" type="textarea" :rows="5" readonly />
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
import { listCallLog, getCallLog, delCallLog, cleanCallLog } from '@/api/ai/calllog'
import { optionselectVendor } from '@/api/ai/vendor'

export default {
  name: 'AiCallLog',
  data() {
    return {
      loading: true,
      showSearch: true,
      ids: [],
      multiple: true,
      total: 0,
      logList: [],
      vendorOptions: [],
      open: false,
      dateRange: [],
      form: {},
      queryParams: {
        pageNum: 1,
        pageSize: 10,
        vendorId: null,
        requestId: null,
        status: null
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
      listCallLog(this.addDateRange(this.queryParams, this.dateRange)).then(res => {
        this.logList = res.data.rows
        this.total = res.data.total
        this.loading = false
      })
    },
    getVendorOptions() {
      optionselectVendor().then(res => {
        this.vendorOptions = res.data || []
      })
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
      this.ids = selection.map(item => item.id)
      this.multiple = !selection.length
    },
    handleView(row) {
      getCallLog(row.id).then(res => {
        this.form = res.data
        this.open = true
      })
    },
    handleDelete(row) {
      const ids = row.id || this.ids
      this.$modal.confirm('是否确认删除选中的调用日志数据？').then(() => {
        return delCallLog(ids)
      }).then(() => {
        this.getList()
        this.$modal.msgSuccess('删除成功')
      })
    },
    handleClean() {
      this.$modal.confirm('是否确认清空所有AI调用日志数据？').then(() => {
        return cleanCallLog()
      }).then(() => {
        this.getList()
        this.$modal.msgSuccess('清空成功')
      })
    },
    handleExport() {
      this.download('ai/calllog/export', this.addDateRange(this.queryParams, this.dateRange), 'ai_call_log.xlsx')
    }
  }
}
</script>
