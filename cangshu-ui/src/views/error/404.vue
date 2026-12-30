<template>
  <div class="error-page">
    <div class="error-code">404</div>
    <div class="error-desc">抱歉，你访问的页面不存在</div>
    <el-button type="primary" @click="$router.push('/')">返回首页</el-button>
  </div>
</template>

<script setup>
</script>

<style lang="scss" scoped>
.error-page {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 60vh;

  .error-code {
    font-size: 120px;
    font-weight: 700;
    color: #dcdfe6;
    line-height: 1.2;
  }

  .error-desc {
    font-size: 16px;
    color: #909399;
    margin: 16px 0 24px;
  }
}
</style>