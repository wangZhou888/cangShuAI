<template>
  <div v-loading="loading" class="app-container">
    <el-row :gutter="20">
      <el-col :span="12" class="card-box">
        <el-card>
          <template v-slot:header>
            <div class="clearfix">
              <span>CPU</span>
            </div>
          </template>
          <el-descriptions :column="2">
            <el-descriptions-item label="核心数">{{ server.cpu.cpuNum }}</el-descriptions-item>
            <el-descriptions-item label="用户使用率">{{ server.cpu.used }}%</el-descriptions-item>
            <el-descriptions-item label="系统使用率">{{ server.cpu.sys }}%</el-descriptions-item>
            <el-descriptions-item label="当前空闲率">{{ server.cpu.free }}%</el-descriptions-item>
          </el-descriptions>
        </el-card>
      </el-col>
      <el-col :span="12" class="card-box">
        <el-card>
          <template v-slot:header>
            <div class="clearfix">
              <span>内存</span>
            </div>
          </template>
          <el-descriptions :column="3">
            <el-descriptions-item label="总内存">{{ server.mem.total }}</el-descriptions-item>
            <el-descriptions-item label="已用内存">{{ server.mem.used }}</el-descriptions-item>
            <el-descriptions-item label="剩余内存">{{ server.mem.free }}</el-descriptions-item>
            <el-descriptions-item label="使用率" :span="3">
              <el-progress :percentage="server.mem.usage" :stroke-width="18" :text-inside="true" :status="progressStatus(server.mem.usage)" />
            </el-descriptions-item>
          </el-descriptions>
        </el-card>
      </el-col>
    </el-row>
    <el-row :gutter="20">
      <el-col :span="12" class="card-box">
        <el-card>
          <template v-slot:header>
            <div class="clearfix">
              <span>服务器信息</span>
            </div>
          </template>
          <el-descriptions :column="1">
            <el-descriptions-item label="服务器名称">{{ server.sys.computerName }}</el-descriptions-item>
            <el-descriptions-item label="操作系统">{{ server.sys.osName }}</el-descriptions-item>
            <el-descriptions-item label="服务器IP">{{ server.sys.computerIp }}</el-descriptions-item>
            <el-descriptions-item label="系统架构">{{ server.sys.osArch }}</el-descriptions-item>
          </el-descriptions>
        </el-card>
      </el-col>
      <el-col :span="12" class="card-box">
        <el-card>
          <template v-slot:header>
            <div class="clearfix">
              <span>Java 虚拟机信息</span>
            </div>
          </template>
          <el-descriptions :column="1">
            <el-descriptions-item label="JDK 名称">{{ server.jvm.name }}</el-descriptions-item>
            <el-descriptions-item label="JDK 版本">{{ server.jvm.version }}</el-descriptions-item>
            <el-descriptions-item label="启动时间">{{ server.jvm.startTime }}</el-descriptions-item>
            <el-descriptions-item label="运行时长">{{ server.jvm.runTime }}</el-descriptions-item>
            <el-descriptions-item label="安装路径">{{ server.jvm.home }}</el-descriptions-item>
            <el-descriptions-item label="项目路径">{{ server.sys.userDir }}</el-descriptions-item>
          </el-descriptions>
        </el-card>
      </el-col>
    </el-row>
    <el-row>
      <el-col :span="24" class="card-box">
        <el-card>
          <template v-slot:header>
            <div class="clearfix">
              <span>磁盘状态</span>
            </div>
          </template>
          <el-table :data="server.sysFiles">
            <el-table-column label="盘符路径" align="center" prop="dirName" />
            <el-table-column label="文件系统" align="center" prop="sysTypeName" />
            <el-table-column label="盘符类型" align="center" prop="typeName" />
            <el-table-column label="总大小" align="center" prop="total" />
            <el-table-column label="可用大小" align="center" prop="free" />
            <el-table-column label="已用大小" align="center" prop="used" />
            <el-table-column label="已用百分比" align="center" prop="usage" min-width="160">
              <template v-slot:default="scope">
                <el-progress :percentage="scope.row.usage" :stroke-width="18" :text-inside="true" :status="progressStatus(scope.row.usage)" />
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script>
import { getServer } from '@/api/monitor/server'

export default {
  name: 'Server',
  data() {
    return {
      loading: true,
      server: {
        cpu: {},
        mem: {},
        jvm: {},
        sys: {},
        sysFiles: []
      }
    }
  },
  created() {
    this.getList()
  },
  methods: {
    getList() {
      this.loading = true
      getServer().then(res => {
        this.server = res.data
        this.loading = false
      })
    },
    progressStatus(usage) {
      return usage > 80 ? 'exception' : 'success'
    }
  }
}
</script>

<style scoped>
.card-box {
  margin-bottom: 20px;
}
</style>