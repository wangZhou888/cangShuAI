<template>
  <div class="app-container">
    <el-form v-show="showSearch" ref="queryForm" :model="queryParams" :inline="true" label-width="68px">
      <el-form-item label="会话标题" prop="title">
        <el-input v-model="queryParams.title" placeholder="请输入会话标题" clearable style="width: 200px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="handleQuery">搜索</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button v-hasPermi="['ai:conversation:remove']" type="danger" plain :disabled="multiple" @click="handleDelete">删除</el-button>
      </el-col>
      <right-toolbar v-model:show-search="showSearch" @query-table="getList" />
    </el-row>

    <el-table v-loading="loading" :data="conversationList" @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="55" align="center" />
      <el-table-column label="会话标题" align="center" prop="title" min-width="220" :show-overflow-tooltip="true" />
      <el-table-column label="会话ID" align="center" prop="conversationId" min-width="200" :show-overflow-tooltip="true" />
      <el-table-column label="最近模型" align="center" prop="modelName" width="160" />
      <el-table-column label="最近活跃" align="center" prop="lastTime" width="170" />
      <el-table-column label="创建时间" align="center" prop="createTime" width="170" />
      <el-table-column label="操作" align="center" width="160" class-name="small-padding fixed-width">
        <template v-slot:default="scope">
          <el-button v-hasPermi="['ai:conversation:query']" link type="primary" @click="handleViewMessages(scope.row)">消息</el-button>
          <el-button v-hasPermi="['ai:conversation:remove']" link type="danger" @click="handleDelete(scope.row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination
      v-show="total > 0"
      v-model:page="queryParams.pageNum"
      v-model:limit="queryParams.pageSize"
      :total="total"
      @pagination="getList"
    />

    <!-- 消息回看对话框 -->
    <el-dialog v-model="messagesOpen" :title="'会话消息：' + (currentConversation && currentConversation.title || '')" width="760px" append-to-body>
      <el-table v-loading="messagesLoading" :data="messageList" max-height="480">
        <el-table-column label="角色" align="center" prop="msgRole" width="90">
          <template v-slot:default="scope">
            <el-tag :type="scope.row.msgRole === 'user' ? 'primary' : scope.row.msgRole === 'assistant' ? 'success' : 'info'" size="small">
              {{ scope.row.msgRole }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="内容" align="left" prop="content" min-width="300" :show-overflow-tooltip="true" />
        <el-table-column label="引擎" align="center" prop="engine" width="110" />
        <el-table-column label="tokens" align="center" width="90">
          <template v-slot:default="scope">
            <span>{{ scope.row.totalTokens == null ? '-' : scope.row.totalTokens }}</span>
          </template>
        </el-table-column>
        <el-table-column label="时间" align="center" prop="createTime" width="160" />
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup name="AiConversation">
import { getCurrentInstance, onMounted, reactive, ref, toRefs } from 'vue'
import { listConversation, getMessages, delConversation } from '@/api/ai/conversation'

const { proxy } = getCurrentInstance()

const loading = ref(false)
const showSearch = ref(true)
const multiple = ref(true)
const total = ref(0)
const conversationList = ref([])
const ids = ref([])

const messagesOpen = ref(false)
const messagesLoading = ref(false)
const messageList = ref([])
const currentConversation = ref(null)

const data = reactive({
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    title: undefined
  }
})
const { queryParams } = toRefs(data)

function getList() {
  loading.value = true
  listConversation(queryParams.value)
    .then((res) => {
      conversationList.value = res.data.rows || []
      total.value = res.data.total || 0
    })
    .finally(() => {
      loading.value = false
    })
}

function handleQuery() {
  queryParams.value.pageNum = 1
  getList()
}

function resetQuery() {
  proxy.resetForm('queryForm')
  handleQuery()
}

function handleSelectionChange(selection) {
  ids.value = selection.map((item) => item.id)
  multiple.value = !selection.length
}

function handleViewMessages(row) {
  currentConversation.value = row
  messagesOpen.value = true
  messagesLoading.value = true
  getMessages(row.conversationId)
    .then((res) => {
      messageList.value = res.data || []
    })
    .finally(() => {
      messagesLoading.value = false
    })
}

function handleDelete(row) {
  const deleteIds = row && row.id ? [row.id] : ids.value
  proxy.$modal
    .confirm('删除会话将连带清除其全部消息与服务器端记忆，是否继续？')
    .then(() => delConversation(deleteIds))
    .then(() => {
      proxy.$modal.msgSuccess('删除成功')
      getList()
    })
    .catch(() => {})
}

onMounted(() => {
  getList()
})
</script>
