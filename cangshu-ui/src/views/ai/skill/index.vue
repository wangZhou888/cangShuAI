<template>
  <div class="app-container">
    <el-form v-show="showSearch" ref="queryForm" :model="queryParams" :inline="true" label-width="68px">
      <el-form-item label="技能名称" prop="skillName">
        <el-input v-model="queryParams.skillName" placeholder="请输入技能名称" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="状态" prop="status">
        <el-select v-model="queryParams.status" placeholder="技能状态" clearable style="width: 180px">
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
        <el-button v-hasPermi="['ai:skill:add']" type="primary" plain @click="handleAdd">新增</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['ai:skill:edit']" type="success" plain :disabled="single" @click="handleUpdate">修改</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['ai:skill:remove']" type="danger" plain :disabled="multiple" @click="handleDelete">删除</el-button>
      </el-col>
      <right-toolbar v-model:show-search="showSearch" @query-table="getList" />
    </el-row>

    <el-alert
      type="info"
      :closable="false"
      class="mb8"
      title="技能是仅自己可见、可维护的系统提示词模板：在 AI 对话页选中后，本轮回答按该技能设定进行。技能内容不可覆盖平台安全规则，也不会获得任何额外系统权限。"
    />

    <el-table v-loading="loading" :data="skillList" @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="55" align="center" />
      <el-table-column label="技能名称" align="center" prop="skillName" :show-overflow-tooltip="true" />
      <el-table-column label="类型" align="center" width="110">
        <template v-slot:default="scope">
          <el-tag :type="scope.row.skillType === 'rag' ? 'warning' : 'info'">{{ scope.row.skillType === 'rag' ? '知识库RAG' : '提示词' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="技能描述" align="center" prop="description" :show-overflow-tooltip="true" />
      <el-table-column label="内容预览" align="center" prop="content" :show-overflow-tooltip="true">
        <template v-slot:default="scope">
          <span>{{ contentPreview(scope.row.content) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" align="center" width="80">
        <template v-slot:default="scope">
          <el-tag :type="scope.row.status === '1' ? 'success' : 'danger'">{{ scope.row.status === '1' ? '正常' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="创建时间" align="center" prop="createTime" width="160" />
      <el-table-column label="操作" align="center" width="210" class-name="small-padding fixed-width">
        <template v-slot:default="scope">
          <el-button v-if="scope.row.skillType === 'rag'" v-hasPermi="['ai:skill:query']" link type="warning" @click="openKnowledge(scope.row)">知识库</el-button>
          <el-button v-hasPermi="['ai:skill:edit']" link type="primary" @click="handleUpdate(scope.row)">修改</el-button>
          <el-button v-hasPermi="['ai:skill:remove']" link type="danger" @click="handleDelete(scope.row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" :total="total" @pagination="getList" />

    <!-- 添加或修改技能对话框 -->
    <el-dialog v-model="open" :title="title" width="680px" append-to-body>
      <el-form ref="skillFormRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="技能名称" prop="skillName">
          <el-input v-model="form.skillName" placeholder="如：代码评审助手" maxlength="64" show-word-limit />
        </el-form-item>
        <el-form-item label="技能描述" prop="description">
          <el-input v-model="form.description" placeholder="一句话说明用途（对话页下拉展示）" maxlength="500" show-word-limit />
        </el-form-item>
        <el-form-item label="技能类型" prop="skillType">
          <el-radio-group v-model="form.skillType">
            <el-radio value="prompt">提示词</el-radio>
            <el-radio value="rag">知识库RAG</el-radio>
          </el-radio-group>
          <div class="type-tip">知识库RAG：上传 txt/md/pdf/docx 文档，对话时自动检索相关内容辅助回答（默认用内置向量模型，可由管理员配置远程模型）</div>
        </el-form-item>
        <el-form-item label="技能内容" prop="content">
          <el-input
            v-model="form.content"
            type="textarea"
            :rows="10"
            placeholder="即系统提示词，用于设定回答的角色、风格与任务偏好。例如：你是一名资深Java工程师，评审代码时按【安全/性能/可读性】三个维度给出分级建议。"
            maxlength="8192"
            show-word-limit
          />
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

    <!-- 知识库文档管理对话框（rag 技能） -->
    <el-dialog v-model="knowledgeOpen" :title="'知识库 - ' + knowledgeSkillName" width="720px" append-to-body>
      <el-alert
        type="info"
        :closable="false"
        class="mb8"
        title="上传 txt/md/pdf/docx 文档（单份不超过 10MB，提取文本不超过 10万字符），按段落分块并向量化，原件同步保存。对话选中本技能时，按提问检索最相关的片段注入上下文。"
      />
      <el-row class="mb8">
        <el-upload
          action="#"
          :show-file-list="false"
          :http-request="handleUploadDoc"
          accept=".txt,.md,.markdown,.pdf,.docx"
          :disabled="docUploading"
        >
          <el-button type="primary" plain :loading="docUploading">{{ docUploading ? '分块向量化中…' : '上传文档' }}</el-button>
        </el-upload>
      </el-row>
      <el-table v-loading="docLoading" :data="documents">
        <el-table-column label="文档名称" align="center" prop="docName" :show-overflow-tooltip="true" />
        <el-table-column label="类型" align="center" prop="fileType" width="70" />
        <el-table-column label="分块数" align="center" prop="chunkCount" width="80" />
        <el-table-column label="字符数" align="center" prop="charCount" width="90" />
        <el-table-column label="上传时间" align="center" prop="createTime" width="160" />
        <el-table-column label="操作" align="center" width="80">
          <template v-slot:default="scope">
            <el-button v-hasPermi="['ai:skill:edit']" link type="danger" @click="handleDeleteDoc(scope.row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!docLoading && !documents.length" description="暂无文档，上传后对话即可检索" :image-size="60" />
    </el-dialog>
  </div>
</template>

<script>
import { listSkill, getSkill, addSkill, updateSkill, delSkill, listSkillDocuments, uploadSkillDocument, delSkillDocument } from '@/api/ai/skill'

export default {
  name: 'AiSkill',
  data() {
    return {
      loading: true,
      showSearch: true,
      ids: [],
      single: true,
      multiple: true,
      total: 0,
      skillList: [],
      open: false,
      title: '',
      knowledgeOpen: false,
      knowledgeSkillId: null,
      knowledgeSkillName: '',
      documents: [],
      docLoading: false,
      docUploading: false,
      queryParams: {
        pageNum: 1,
        pageSize: 10,
        skillName: null,
        status: null
      },
      form: {},
      rules: {
        skillName: [{ required: true, message: '技能名称不能为空', trigger: 'blur' }],
        content: [{ required: true, message: '技能内容不能为空', trigger: 'blur' }]
      }
    }
  },
  created() {
    this.getList()
  },
  methods: {
    getList() {
      this.loading = true
      listSkill(this.queryParams).then(res => {
        this.skillList = res.data.rows
        this.total = res.data.total
        this.loading = false
      })
    },
    contentPreview(content) {
      if (!content) return '-'
      const oneLine = content.replace(/\s+/g, ' ')
      return oneLine.length > 50 ? oneLine.slice(0, 50) + '…' : oneLine
    },
    cancel() {
      this.open = false
      this.reset()
    },
    reset() {
      this.form = {
        id: null,
        skillName: null,
        description: null,
        skillType: 'prompt',
        content: null,
        status: '1',
        remark: null
      }
      this.resetForm('skillFormRef')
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
      this.title = '添加技能'
    },
    handleUpdate(row) {
      this.reset()
      const id = row.id || this.ids[0]
      getSkill(id).then(res => {
        this.form = res.data
        this.open = true
        this.title = '修改技能'
      })
    },
    submitForm() {
      this.$refs.skillFormRef.validate(valid => {
        if (!valid) {
          return
        }
        if (this.form.id != null) {
          updateSkill(this.form).then(() => {
            this.$modal.msgSuccess('修改成功')
            this.open = false
            this.getList()
          })
        } else {
          addSkill(this.form).then(() => {
            this.$modal.msgSuccess('新增成功')
            this.open = false
            this.getList()
          })
        }
      })
    },
    handleDelete(row) {
      const ids = row.id || this.ids
      this.$modal.confirm('是否确认删除选中的技能？删除后对话页将无法再选用，知识库文档一并清除。').then(() => {
        return delSkill(ids)
      }).then(() => {
        this.getList()
        this.$modal.msgSuccess('删除成功')
      }).catch(() => {})
    },
    openKnowledge(row) {
      this.knowledgeSkillId = row.id
      this.knowledgeSkillName = row.skillName
      this.knowledgeOpen = true
      this.loadDocuments()
    },
    loadDocuments() {
      this.docLoading = true
      listSkillDocuments(this.knowledgeSkillId).then(res => {
        this.documents = res.data || []
      }).finally(() => {
        this.docLoading = false
      })
    },
    handleUploadDoc(options) {
      this.docUploading = true
      uploadSkillDocument(this.knowledgeSkillId, options.file).then(() => {
        this.$modal.msgSuccess('文档入库成功')
        this.loadDocuments()
      }).catch(() => {}).finally(() => {
        this.docUploading = false
      })
    },
    handleDeleteDoc(row) {
      this.$modal.confirm('是否确认删除文档【' + row.docName + '】？其全部分块、向量与原件文件一并清除。').then(() => {
        return delSkillDocument(this.knowledgeSkillId, row.id)
      }).then(() => {
        this.$modal.msgSuccess('删除成功')
        this.loadDocuments()
      }).catch(() => {})
    }
  }
}
</script>

<style scoped>
.type-tip {
  width: 100%;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  line-height: 1.5;
}
</style>
