<template>
  <div class="app-container">
    <el-form v-show="showSearch" ref="queryForm" :model="queryParams" :inline="true" label-width="68px">
      <el-form-item label="表名称" prop="tableName">
        <el-input v-model="queryParams.tableName" placeholder="请输入表名称" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="表描述" prop="tableComment">
        <el-input v-model="queryParams.tableComment" placeholder="请输入表描述" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="handleQuery">搜索</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button v-hasPermi="['tool:gen:code']" type="primary" plain :disabled="multiple" @click="handleGenTable">生成代码</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['tool:gen:import']" type="info" plain @click="openImportTable">导入</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['tool:gen:remove']" type="danger" plain :disabled="multiple" @click="handleDelete">删除</el-button>
      </el-col>
      <right-toolbar v-model:show-search="showSearch" @query-table="getList" />
    </el-row>

    <el-table v-loading="loading" :data="tableList" @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="55" align="center" />
      <el-table-column label="序号" type="index" width="60" align="center" />
      <el-table-column label="表名称" align="center" prop="tableName" :show-overflow-tooltip="true" />
      <el-table-column label="表描述" align="center" prop="tableComment" :show-overflow-tooltip="true" />
      <el-table-column label="实体" align="center" prop="className" :show-overflow-tooltip="true" />
      <el-table-column label="创建时间" align="center" prop="createTime" width="160">
        <template v-slot:default="scope">
          <span>{{ parseTime(scope.row.createTime) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="更新时间" align="center" prop="updateTime" width="160">
        <template v-slot:default="scope">
          <span>{{ parseTime(scope.row.updateTime) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" align="center" width="330" class-name="small-padding fixed-width">
        <template v-slot:default="scope">
          <el-button v-hasPermi="['tool:gen:query']" type="text" @click="handlePreview(scope.row)">预览</el-button>
          <el-button v-hasPermi="['tool:gen:edit']" type="text" @click="handleEditTable(scope.row)">编辑</el-button>
          <el-button v-hasPermi="['tool:gen:remove']" type="text" @click="handleDelete(scope.row)">删除</el-button>
          <el-button v-hasPermi="['tool:gen:edit']" type="text" @click="handleSyncTable(scope.row)">同步</el-button>
          <el-button v-hasPermi="['tool:gen:code']" type="text" @click="handleGenTable(scope.row)">生成代码</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" :total="total" @pagination="getList" />

    <!-- 代码预览 -->
    <el-dialog v-model="preview.open" :title="preview.title" width="80%" top="5vh" append-to-body>
      <el-tabs v-model="preview.activeName">
        <el-tab-pane v-for="(value, key) in preview.data" :key="key" :label="fileName(key)" :name="key">
          <el-button type="text" style="float: right" @click="copyCode(value)">复制</el-button>
          <pre class="code-preview">{{ value }}</pre>
        </el-tab-pane>
      </el-tabs>
    </el-dialog>

    <!-- 导入数据库表 -->
    <el-dialog v-model="importOpen" title="导入表" width="800px" top="5vh" append-to-body>
      <el-form ref="importForm" :model="dbTableQuery" :inline="true">
        <el-form-item label="表名称" prop="tableName">
          <el-input v-model="dbTableQuery.tableName" placeholder="请输入表名称" clearable style="width: 180px" @keyup.enter="handleDbQuery" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleDbQuery">搜索</el-button>
          <el-button @click="resetDbQuery">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table ref="importTableRef" v-loading="dbTableLoading" :data="dbTableList" height="260px" @row-click="handleDbRowClick" @selection-change="handleDbSelectionChange">
        <el-table-column type="selection" width="55" align="center" />
        <el-table-column label="序号" type="index" width="60" align="center" />
        <el-table-column label="表名称" align="center" prop="tableName" />
        <el-table-column label="表描述" align="center" prop="tableComment" />
        <el-table-column label="创建时间" align="center" prop="createTime" />
      </el-table>

      <pagination v-show="dbTableTotal > 0" v-model:page="dbTableQuery.pageNum" v-model:limit="dbTableQuery.pageSize" :total="dbTableTotal" @pagination="getDbTableList" />

      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" :disabled="dbTableNames.length === 0" @click="handleImportTable">确 定</el-button>
          <el-button @click="importOpen = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script>
import { saveAs } from 'file-saver'
import { listTable, listDbTable, importTable, delTable, previewTable, syncTable, downloadCode } from '@/api/tool/gen'

export default {
  name: 'Gen',
  data() {
    return {
      loading: true,
      showSearch: true,
      tableList: [],
      total: 0,
      tableIds: [],
      tableNames: [],
      multiple: true,
      importOpen: false,
      dbTableList: [],
      dbTableTotal: 0,
      dbTableLoading: true,
      dbTableNames: [],
      preview: {
        open: false,
        title: '代码预览',
        data: {},
        activeName: ''
      },
      queryParams: {
        pageNum: 1,
        pageSize: 10,
        tableName: null,
        tableComment: null
      },
      dbTableQuery: {
        pageNum: 1,
        pageSize: 10,
        tableName: null
      }
    }
  },
  created() {
    this.getList()
  },
  methods: {
    getList() {
      this.loading = true
      listTable(this.queryParams).then(res => {
        this.tableList = res.data.rows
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
      this.tableIds = selection.map(item => item.tableId)
      this.tableNames = selection.map(item => item.tableName)
      this.multiple = !selection.length
    },
    getDbTableList() {
      this.dbTableLoading = true
      listDbTable(this.dbTableQuery).then(res => {
        this.dbTableList = res.data.rows
        this.dbTableTotal = res.data.total
        this.dbTableLoading = false
      })
    },
    handleDbQuery() {
      this.dbTableQuery.pageNum = 1
      this.getDbTableList()
    },
    resetDbQuery() {
      this.resetForm('importForm')
      this.handleDbQuery()
    },
    handleDbRowClick(row) {
      this.$refs.importTableRef.toggleRowSelection(row)
    },
    handleDbSelectionChange(selection) {
      this.dbTableNames = selection.map(item => item.tableName)
    },
    openImportTable() {
      this.dbTableNames = []
      this.dbTableQuery = { pageNum: 1, pageSize: 10, tableName: null }
      this.importOpen = true
      this.getDbTableList()
    },
    handleImportTable() {
      if (this.dbTableNames.length === 0) {
        this.$modal.msgError('请选择要导入的表')
        return
      }
      importTable({ tables: this.dbTableNames.join(',') }).then(() => {
        this.$modal.msgSuccess('导入成功')
        this.importOpen = false
        this.getList()
      })
    },
    fileName(key) {
      const path = String(key)
      return path.substring(path.lastIndexOf('/') + 1)
    },
    handlePreview(row) {
      previewTable(row.tableId).then(res => {
        const data = res.data || {}
        const keys = Object.keys(data)
        this.preview.data = data
        this.preview.activeName = keys.length > 0 ? keys[0] : ''
        this.preview.open = true
      })
    },
    copyCode(value) {
      const text = String(value)
      if (navigator.clipboard && window.isSecureContext) {
        navigator.clipboard.writeText(text).then(() => this.$modal.msgSuccess('复制成功'))
        return
      }
      const textarea = document.createElement('textarea')
      textarea.value = text
      textarea.style.position = 'fixed'
      textarea.style.opacity = '0'
      document.body.appendChild(textarea)
      textarea.select()
      document.execCommand('copy')
      document.body.removeChild(textarea)
      this.$modal.msgSuccess('复制成功')
    },
    handleEditTable(row) {
      this.$router.push('/tool/gen-edit/index/' + row.tableId)
    },
    handleSyncTable(row) {
      this.$modal.confirm('确认要同步表结构「' + row.tableName + '」吗？').then(() => {
        return syncTable(row.tableName)
      }).then(() => {
        this.$modal.msgSuccess('同步成功')
        this.getList()
      })
    },
    handleDelete(row) {
      const tableIds = row && row.tableId ? [row.tableId] : this.tableIds
      if (tableIds.length === 0) {
        this.$modal.msgError('请选择要删除的数据')
        return
      }
      this.$modal.confirm('是否确认删除选中的生成配置？').then(() => {
        return delTable(tableIds.join(','))
      }).then(() => {
        this.getList()
        this.$modal.msgSuccess('删除成功')
      })
    },
    handleGenTable(row) {
      const tableNames = row && row.tableName ? row.tableName : this.tableNames.join(',')
      if (!tableNames) {
        this.$modal.msgError('请选择要生成的数据')
        return
      }
      this.$modal.confirm('确认要生成代码吗？').then(() => {
        return downloadCode(tableNames)
      }).then(data => {
        saveAs(new Blob([data], { type: 'application/zip' }), 'cangshu-generator.zip')
        this.$modal.msgSuccess('生成成功，已开始下载')
      })
    }
  }
}
</script>

<style scoped>
.code-preview {
  max-height: 520px;
  overflow: auto;
  padding: 10px;
  margin: 0;
  background: #f5f7fa;
  border-radius: 4px;
  font-size: 12px;
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-all;
}
</style>