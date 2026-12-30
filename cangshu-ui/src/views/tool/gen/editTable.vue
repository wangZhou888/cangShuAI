<template>
  <div class="app-container">
    <el-card>
      <el-tabs v-model="activeName">
        <el-tab-pane label="基本信息" name="basic">
          <el-form ref="basicRef" :model="info" :rules="basicRules" label-width="110px">
            <el-row>
              <el-col :span="12">
                <el-form-item label="表名称" prop="tableName">
                  <el-input v-model="info.tableName" disabled />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="表描述" prop="tableComment">
                  <el-input v-model="info.tableComment" placeholder="请输入表描述" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="实体类名称" prop="className">
                  <el-input v-model="info.className" placeholder="请输入实体类名称" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="模板类型" prop="tplCategory">
                  <el-select v-model="info.tplCategory" style="width: 100%">
                    <el-option v-for="item in tplCategoryOptions" :key="item.value" :label="item.label" :value="item.value" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="生成包路径" prop="packageName">
                  <el-input v-model="info.packageName" placeholder="请输入生成包路径" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="生成模块名" prop="moduleName">
                  <el-input v-model="info.moduleName" placeholder="请输入生成模块名" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="生成业务名" prop="businessName">
                  <el-input v-model="info.businessName" placeholder="请输入生成业务名" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="生成功能名" prop="functionName">
                  <el-input v-model="info.functionName" placeholder="请输入生成功能名" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="作者" prop="functionAuthor">
                  <el-input v-model="info.functionAuthor" placeholder="请输入作者" />
                </el-form-item>
              </el-col>
              <el-col :span="24">
                <el-form-item label="备注" prop="remark">
                  <el-input v-model="info.remark" type="textarea" :rows="3" placeholder="请输入备注" />
                </el-form-item>
              </el-col>
            </el-row>
          </el-form>
        </el-tab-pane>

        <el-tab-pane label="字段信息" name="columns">
          <el-table :data="info.columns" max-height="560px">
            <el-table-column label="序号" type="index" width="55" align="center" />
            <el-table-column label="字段列名" prop="columnName" width="150" :show-overflow-tooltip="true" />
            <el-table-column label="字段描述" width="170">
              <template v-slot:default="scope">
                <el-input v-model="scope.row.columnComment" />
              </template>
            </el-table-column>
            <el-table-column label="物理类型" prop="columnType" width="120" :show-overflow-tooltip="true" />
            <el-table-column label="Java类型" width="150">
              <template v-slot:default="scope">
                <el-select v-model="scope.row.javaType">
                  <el-option v-for="item in javaTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="Java属性" width="150">
              <template v-slot:default="scope">
                <el-input v-model="scope.row.javaField" />
              </template>
            </el-table-column>
            <el-table-column label="插入" width="70" align="center">
              <template v-slot:default="scope">
                <el-checkbox v-model="scope.row.isInsert" true-value="1" false-value="0" :disabled="scope.row.isPk === '1' && scope.row.isIncrement === '1'" />
              </template>
            </el-table-column>
            <el-table-column label="编辑" width="70" align="center">
              <template v-slot:default="scope">
                <el-checkbox v-model="scope.row.isEdit" true-value="1" false-value="0" :disabled="scope.row.isPk === '1' && scope.row.isIncrement === '1'" />
              </template>
            </el-table-column>
            <el-table-column label="列表" width="70" align="center">
              <template v-slot:default="scope">
                <el-checkbox v-model="scope.row.isList" true-value="1" false-value="0" />
              </template>
            </el-table-column>
            <el-table-column label="查询" width="70" align="center">
              <template v-slot:default="scope">
                <el-checkbox v-model="scope.row.isQuery" true-value="1" false-value="0" />
              </template>
            </el-table-column>
            <el-table-column label="查询方式" width="130">
              <template v-slot:default="scope">
                <el-select v-model="scope.row.queryType" :disabled="scope.row.isQuery !== '1'">
                  <el-option v-for="item in queryTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="必填" width="70" align="center">
              <template v-slot:default="scope">
                <el-checkbox v-model="scope.row.isRequired" true-value="1" false-value="0" />
              </template>
            </el-table-column>
            <el-table-column label="显示类型" width="140">
              <template v-slot:default="scope">
                <el-select v-model="scope.row.htmlType">
                  <el-option v-for="item in htmlTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="字典类型" width="180">
              <template v-slot:default="scope">
                <el-select v-model="scope.row.dictType" clearable filterable allow-create placeholder="请选择" :disabled="!dictEnabled(scope.row)">
                  <el-option v-for="dictType in dictTypeOptions" :key="dictType.dictType" :label="dictType.dictType" :value="dictType.dictType" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="排序" width="90" align="center">
              <template v-slot:default="scope">
                <el-input v-model.number="scope.row.sort" />
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="生成信息" name="genInfo">
          <el-form label-width="110px">
            <el-row>
              <el-col :span="12">
                <el-form-item label="生成模板">
                  <el-radio-group v-model="info.genType">
                    <el-radio value="0">zip 压缩包</el-radio>
                    <el-radio value="1">自定义路径</el-radio>
                  </el-radio-group>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="前端类型">
                  <el-input v-model="info.tplWebType" disabled />
                </el-form-item>
              </el-col>
            </el-row>
          </el-form>
          <el-alert v-if="info.tplCategory === 'tree'" type="info" :closable="false" show-icon
            title="树表模板按 id / parentId 命名约定构建树结构，请确认表中存在对应字段；生成后如字段名不同，可在生成代码中调整。" />
          <el-alert v-if="info.genType === '1'" type="warning" :closable="false" show-icon
            title="自定义路径暂未开放，生成时仍会输出 zip 压缩包。" />
        </el-tab-pane>
      </el-tabs>

      <el-form label-width="110px">
        <el-form-item style="text-align: center; margin: 10px 0 0 -110px">
          <el-button type="primary" @click="submitForm">保存</el-button>
          <el-button @click="close">返回</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script>
import { getGenTable, updateGenTable } from '@/api/tool/gen'
import { listType } from '@/api/system/dict/type'

export default {
  name: 'GenEdit',
  data() {
    return {
      tableId: undefined,
      activeName: 'basic',
      info: {},
      dictTypeOptions: [],
      tplCategoryOptions: [
        { label: '单表（增删改查）', value: 'crud' },
        { label: '树表（增删改查）', value: 'tree' }
      ],
      javaTypeOptions: [
        { label: 'String', value: 'String' },
        { label: 'Integer', value: 'Integer' },
        { label: 'Long', value: 'Long' },
        { label: 'Double', value: 'Double' },
        { label: 'BigDecimal', value: 'BigDecimal' },
        { label: 'LocalDate', value: 'LocalDate' },
        { label: 'LocalDateTime', value: 'LocalDateTime' }
      ],
      htmlTypeOptions: [
        { label: '文本框', value: 'input' },
        { label: '文本域', value: 'textarea' },
        { label: '下拉框', value: 'select' },
        { label: '单选框', value: 'radio' },
        { label: '复选框', value: 'checkbox' },
        { label: '日期控件', value: 'datetime' },
        { label: '图片上传', value: 'imageUpload' },
        { label: '文件上传', value: 'fileUpload' },
        { label: '富文本控件', value: 'editor' }
      ],
      queryTypeOptions: [
        { label: '=', value: 'EQ' },
        { label: '!=', value: 'NE' },
        { label: '>', value: 'GT' },
        { label: '>=', value: 'GTE' },
        { label: '<', value: 'LT' },
        { label: '<=', value: 'LTE' },
        { label: 'BETWEEN', value: 'BETWEEN' },
        { label: 'LIKE', value: 'LIKE' }
      ],
      basicRules: {
        tableName: [{ required: true, message: '表名称不能为空', trigger: 'blur' }],
        tableComment: [{ required: true, message: '表描述不能为空', trigger: 'blur' }],
        className: [{ required: true, message: '实体类名称不能为空', trigger: 'blur' }],
        tplCategory: [{ required: true, message: '模板类型不能为空', trigger: 'change' }],
        packageName: [{ required: true, message: '生成包路径不能为空', trigger: 'blur' }],
        moduleName: [{ required: true, message: '生成模块名不能为空', trigger: 'blur' }],
        businessName: [{ required: true, message: '生成业务名不能为空', trigger: 'blur' }],
        functionName: [{ required: true, message: '生成功能名不能为空', trigger: 'blur' }]
      }
    }
  },
  created() {
    this.tableId = this.$route.params.tableId
    this.getGenTable()
    listType({ pageNum: 1, pageSize: 200 }).then(res => {
      this.dictTypeOptions = res.data.rows || []
    }).catch(() => {
      this.dictTypeOptions = []
    })
  },
  methods: {
    getGenTable() {
      getGenTable(this.tableId).then(res => {
        const data = res.data || {}
        data.genType = data.genType || '0'
        data.tplWebType = data.tplWebType || 'element-plus'
        data.tplCategory = data.tplCategory || 'crud'
        data.columns = data.columns || []
        this.info = data
      })
    },
    dictEnabled(row) {
      return ['select', 'radio', 'checkbox'].includes(row.htmlType)
    },
    submitForm() {
      this.$refs.basicRef.validate(valid => {
        if (!valid) {
          this.activeName = 'basic'
          return
        }
        const invalidColumn = (this.info.columns || []).find(column => !column.columnComment || !column.javaField)
        if (invalidColumn) {
          this.activeName = 'columns'
          this.$modal.msgError('字段描述与 Java 属性不能为空')
          return
        }
        updateGenTable(this.info).then(() => {
          this.$modal.msgSuccess('保存成功')
        })
      })
    },
    close() {
      this.$router.push('/tool/gen')
    }
  }
}
</script>