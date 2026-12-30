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
          <el-option v-for="dict in dictOptions.sys_job_status" :key="dict.dictValue" :label="dict.dictLabel" :value="dict.dictValue" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="handleQuery">搜索</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button v-hasPermi="['monitor:job:add']" type="primary" plain @click="handleAdd">新增</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['monitor:job:edit']" type="success" plain :disabled="single" @click="handleUpdate">修改</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['monitor:job:remove']" type="danger" plain :disabled="multiple" @click="handleDelete">删除</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['monitor:job:export']" type="warning" plain @click="handleExport">导出</el-button>
      </el-col>
      <right-toolbar v-model:show-search="showSearch" @query-table="getList" />
    </el-row>

    <el-table v-loading="loading" :data="jobList" @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="55" align="center" />
      <el-table-column label="任务编号" align="center" prop="jobId" width="100" />
      <el-table-column label="任务名称" align="center" prop="jobName" :show-overflow-tooltip="true" />
      <el-table-column label="任务组名" align="center" prop="jobGroup">
        <template v-slot:default="scope">
          <dict-tag :options="dictOptions.sys_job_group" :value="scope.row.jobGroup" />
        </template>
      </el-table-column>
      <el-table-column label="调用目标字符串" align="center" prop="invokeTarget" :show-overflow-tooltip="true" />
      <el-table-column label="cron 表达式" align="center" prop="cronExpression" :show-overflow-tooltip="true" />
      <el-table-column label="状态" align="center" width="80">
        <template v-slot:default="scope">
          <el-switch
            v-model="scope.row.status"
            active-value="0"
            inactive-value="1"
            @change="handleStatusChange(scope.row)"
          />
        </template>
      </el-table-column>
      <el-table-column label="操作" align="center" width="200" class-name="small-padding fixed-width">
        <template v-slot:default="scope">
          <el-button v-hasPermi="['monitor:job:changeStatus']" link type="primary" @click="handleRun(scope.row)">执行一次</el-button>
          <el-button v-hasPermi="['monitor:job:query']" link type="primary" @click="handleView(scope.row)">任务日志</el-button>
          <el-button v-hasPermi="['monitor:job:edit']" link type="primary" @click="handleUpdate(scope.row)">修改</el-button>
          <el-button v-hasPermi="['monitor:job:remove']" link type="danger" @click="handleDelete(scope.row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" :total="total" @pagination="getList" />

    <!-- 新增 / 修改定时任务 -->
    <el-dialog v-model="open" :title="title" width="700px" append-to-body>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="120px">
        <el-row>
          <el-col :span="12">
            <el-form-item label="任务名称" prop="jobName">
              <el-input v-model="form.jobName" placeholder="请输入任务名称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="任务分组" prop="jobGroup">
              <el-select v-model="form.jobGroup" placeholder="请选择任务分组" style="width: 100%">
                <el-option v-for="dict in dictOptions.sys_job_group" :key="dict.dictValue" :label="dict.dictLabel" :value="dict.dictValue" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item prop="invokeTarget">
              <template v-slot:label>
                <span>
                  <el-tooltip placement="top">
                    <template v-slot:content>
                      <div>调用方法示例：</div>
                      <div>sampleTask.run()</div>
                      <div>sampleTask.run('cangshu')</div>
                      <div>sampleTask.runMultiple('cangshu', true, 2000L, 5.0)</div>
                      <div>仅允许调用白名单内的 bean 方法</div>
                    </template>
                    <el-icon><QuestionFilled /></el-icon>
                  </el-tooltip>
                  调用方法
                </span>
              </template>
              <el-input v-model="form.invokeTarget" placeholder="请输入调用目标字符串" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="cron 表达式" prop="cronExpression">
              <el-input v-model="form.cronExpression" placeholder="请输入 cron 执行表达式">
                <template v-slot:append>
                  <el-button @click="showCronHelp = !showCronHelp">示例</el-button>
                </template>
              </el-input>
              <div v-if="showCronHelp" class="cron-help">
                <div v-for="item in cronExamples" :key="item.value" class="cron-item" @click="form.cronExpression = item.value">
                  <span class="cron-value">{{ item.value }}</span>
                  <span class="cron-desc">{{ item.desc }}</span>
                </div>
              </div>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="执行策略" prop="misfirePolicy">
              <el-radio-group v-model="form.misfirePolicy">
                <el-radio-button value="1">立即执行</el-radio-button>
                <el-radio-button value="2">执行一次</el-radio-button>
                <el-radio-button value="3">放弃执行</el-radio-button>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="是否并发" prop="concurrent">
              <el-radio-group v-model="form.concurrent">
                <el-radio-button value="0">允许</el-radio-button>
                <el-radio-button value="1">禁止</el-radio-button>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-radio-group v-model="form.status">
                <el-radio v-for="dict in dictOptions.sys_job_status" :key="dict.dictValue" :value="dict.dictValue">{{ dict.dictLabel }}</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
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
import { listJob, getJob, delJob, addJob, updateJob, changeJobStatus, runJob } from '@/api/monitor/job'
import { getDicts } from '@/api/system/dict/data'

export default {
  name: 'Job',
  data() {
    return {
      loading: true,
      showSearch: true,
      ids: [],
      single: true,
      multiple: true,
      total: 0,
      jobList: [],
      title: '',
      open: false,
      showCronHelp: false,
      dictOptions: {},
      cronExamples: [
        { value: '0/10 * * * * ?', desc: '每 10 秒执行一次' },
        { value: '0 0/1 * * * ?', desc: '每分钟执行一次' },
        { value: '0 0 1 * * ?', desc: '每天 1:00 执行' },
        { value: '0 0 1 1 * ?', desc: '每月 1 日 1:00 执行' },
        { value: '0 0 0 L * ?', desc: '每月最后一天 0:00 执行' },
        { value: '0 0 1 ? * 1#1', desc: '每月第一个周日 1:00 执行' }
      ],
      queryParams: {
        pageNum: 1,
        pageSize: 10,
        jobName: null,
        jobGroup: null,
        status: null
      },
      form: {},
      rules: {
        jobName: [{ required: true, message: '任务名称不能为空', trigger: 'blur' }],
        invokeTarget: [{ required: true, message: '调用目标字符串不能为空', trigger: 'blur' }],
        cronExpression: [{ required: true, message: 'cron 执行表达式不能为空', trigger: 'blur' }]
      }
    }
  },
  created() {
    this.getList()
    this.loadDicts('sys_job_group')
    this.loadDicts('sys_job_status')
  },
  methods: {
    loadDicts(type) {
      getDicts(type).then(res => {
        this.dictOptions[type] = res.data
      })
    },
    getList() {
      this.loading = true
      listJob(this.queryParams).then(res => {
        this.jobList = res.data.rows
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
      this.ids = selection.map(item => item.jobId)
      this.single = selection.length !== 1
      this.multiple = !selection.length
    },
    handleStatusChange(row) {
      const text = row.status === '0' ? '启用' : '暂停'
      const status = row.status
      this.$modal.confirm('确认要"' + text + '""' + row.jobName + '"任务吗？').then(() => {
        return changeJobStatus(row.jobId, status)
      }).then(() => {
        this.$modal.msgSuccess(text + '成功')
      }).catch(() => {
        row.status = status === '0' ? '1' : '0'
      })
    },
    handleRun(row) {
      this.$modal.confirm('确认要立即执行一次"' + row.jobName + '"任务吗？').then(() => {
        return runJob(row.jobId, row.jobGroup)
      }).then(() => {
        this.$modal.msgSuccess('执行成功')
      })
    },
    handleView(row) {
      this.$router.push('/monitor/job-log/index/' + row.jobId)
    },
    handleAdd() {
      this.reset()
      this.form = { jobGroup: 'DEFAULT', misfirePolicy: '3', concurrent: '1', status: '1' }
      this.open = true
      this.title = '新增任务'
    },
    handleUpdate(row) {
      this.reset()
      const jobId = row ? row.jobId : this.ids[0]
      getJob(jobId).then(res => {
        this.form = res.data
        this.open = true
        this.title = '修改任务'
      })
    },
    submitForm() {
      const formRef = this.$refs.formRef
      formRef.validate(valid => {
        if (!valid) {
          return
        }
        const action = this.form.jobId ? updateJob : addJob
        action(this.form).then(() => {
          this.$modal.msgSuccess(this.form.jobId ? '修改成功' : '新增成功')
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
      this.showCronHelp = false
      this.resetForm('formRef')
    },
    handleDelete(row) {
      const jobIds = row ? [row.jobId] : this.ids
      this.$modal.confirm('是否确认删除定时任务编号为"' + jobIds + '"的数据项？').then(() => {
        return delJob(jobIds.join(','))
      }).then(() => {
        this.getList()
        this.$modal.msgSuccess('删除成功')
      })
    },
    handleExport() {
      this.download('monitor/job/export', this.queryParams, 'job.xlsx')
    }
  }
}
</script>

<style scoped>
.cron-help {
  margin-top: 6px;
  border: 1px solid #ebeef5;
  border-radius: 4px;
}

.cron-item {
  display: flex;
  justify-content: space-between;
  padding: 6px 12px;
  font-size: 13px;
  cursor: pointer;
}

.cron-item:hover {
  background-color: #ecf5ff;
}

.cron-value {
  color: #409eff;
  font-family: Consolas, Monaco, monospace;
}

.cron-desc {
  color: #909399;
}
</style>