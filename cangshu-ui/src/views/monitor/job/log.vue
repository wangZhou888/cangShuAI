<template>
  <div class="app-container">
    <el-form v-show="showSearch" ref="queryForm" :model="queryParams" :inline="true" label-width="68px">
      <el-form-item label="任务名称" prop="jobName">
        <el-input v-model="queryParams.jobName" placeholder="请输入任务名称" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="任务组名" prop="jobGroup">
        <el-select v-model="queryParams.jobGroup" placeholder="请选择任务组名" clearable style="width: 180px">
          <el-option v-for="dict in dictOptions.sys_job_group" :key="dict.dictValue" :label="dict.dictLabel" :value="dict.dictValue" />
        </el-select>
      </el-form-item>
      <el-form-item label="任务状态" prop="status">
        <el-select v-model="queryParams.status" placeholder="请选择任务状态" clearable style="width: 180px">
          <el-option v-for="dict in dictOptions.sys_common_status" :key="dict.dictValue" :label="dict.dictLabel" :value="dict.dictValue" />
        </el-select>
      </el-form-item>
      <el-form-item label="执行时间">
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
        <el-button v-hasPermi="['monitor:job:remove']" type="danger" plain :disabled="multiple" @click="handleDelete">删除</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['monitor:job:remove']" type="danger" plain @click="handleClean">清空</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['monitor:job:export']" type="warning" plain @click="handleExport">导出</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="info" plain @click="close">返回</el-button>
      </el-col>
      <right-toolbar v-model:show-search="showSearch" @query-table="getList" />
    </el-row>

    <el-table v-loading="loading" :data="jobLogList" @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="55" align="center" />
      <el-table-column label="日志编号" align="center" prop="jobLogId" width="100" />
      <el-table-column label="任务名称" align="center" prop="jobName" :show-overflow-tooltip="true" />
      <el-table-column label="任务组名" align="center" prop="jobGroup">
        <template v-slot:default="scope">
          <dict-tag :options="dictOptions.sys_job_group" :value="scope.row.jobGroup" />
        </template>
      </el-table-column>
      <el-table-column label="调用目标字符串" align="center" prop="invokeTarget" :show-overflow-tooltip="true" />
      <el-table-column label="日志信息" align="center" prop="jobMessage" :show-overflow-tooltip="true" />
      <el-table-column label="执行状态" align="center" width="100">
        <template v-slot:default="scope">
          <dict-tag :options="dictOptions.sys_common_status" :value="scope.row.status" />
        </template>
      </el-table-column>
      <el-table-column label="执行时间" align="center" prop="createTime" width="160">
        <template v-slot:default="scope">
          <span>{{ parseTime(scope.row.createTime) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" align="center" width="120" class-name="small-padding fixed-width">
        <template v-slot:default="scope">
          <el-button v-hasPermi="['monitor:job:query']" link type="primary" @click="handleView(scope.row)">详细</el-button>
          <el-button v-hasPermi="['monitor:job:remove']" link type="danger" @click="handleDelete(scope.row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" :total="total" @pagination="getList" />

    <!-- 调度日志详情 -->
    <el-dialog v-model="open" title="调度日志详细" width="720px" append-to-body>
      <el-form :model="form" label-width="110px">
        <el-row>
          <el-col :span="12">
            <el-form-item label="日志编号">{{ form.jobLogId }}</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="执行时间">{{ parseTime(form.createTime) }}</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="任务名称">{{ form.jobName }}</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="任务分组">{{ form.jobGroup }}</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="调用方法">{{ form.invokeTarget }}</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="日志信息">{{ form.jobMessage }}</el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="执行状态">
              <div v-if="form.status === '0'">正常</div>
              <div v-else-if="form.status === '1'">失败</div>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="异常信息" :label-width="'110px'">
              <el-input v-model="form.exceptionInfo" type="textarea" :rows="6" readonly />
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
import { listJobLog, delJobLog, cleanJobLog } from '@/api/monitor/jobLog'
import { getJob } from '@/api/monitor/job'
import { getDicts } from '@/api/system/dict/data'

export default {
  name: 'JobLog',
  data() {
    return {
      loading: true,
      showSearch: true,
      ids: [],
      multiple: true,
      total: 0,
      jobLogList: [],
      open: false,
      dateRange: [],
      dictOptions: {},
      form: {},
      queryParams: {
        pageNum: 1,
        pageSize: 10,
        jobName: null,
        jobGroup: null,
        status: null
      }
    }
  },
  created() {
    const jobId = this.$route.params && this.$route.params.jobId
    if (jobId) {
      getJob(jobId).then(res => {
        this.queryParams.jobName = res.data.jobName
        this.queryParams.jobGroup = res.data.jobGroup
        this.getList()
      })
    } else {
      this.getList()
    }
    this.loadDicts('sys_job_group')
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
      listJobLog(this.addDateRange(this.queryParams, this.dateRange)).then(res => {
        this.jobLogList = res.data.rows
        this.total = res.data.total
        this.loading = false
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
      this.ids = selection.map(item => item.jobLogId)
      this.multiple = !selection.length
    },
    handleView(row) {
      this.form = row
      this.open = true
    },
    handleDelete(row) {
      const jobLogIds = row ? [row.jobLogId] : this.ids
      this.$modal.confirm('是否确认删除调度日志编号为"' + jobLogIds + '"的数据项？').then(() => {
        return delJobLog(jobLogIds.join(','))
      }).then(() => {
        this.getList()
        this.$modal.msgSuccess('删除成功')
      })
    },
    handleClean() {
      this.$modal.confirm('是否确认清空所有调度日志数据项？').then(() => {
        return cleanJobLog()
      }).then(() => {
        this.getList()
        this.$modal.msgSuccess('清空成功')
      })
    },
    handleExport() {
      this.download('monitor/jobLog/export', this.addDateRange(this.queryParams, this.dateRange), 'job_log.xlsx')
    },
    close() {
      this.$router.push('/monitor/job')
    }
  }
}
</script>