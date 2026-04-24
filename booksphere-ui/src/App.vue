<template>
  <div id="app">
    <router-view />
  </div>
</template>

<script setup lang="ts">
// 空的脚本，所有逻辑都在路由组件中
</script>

<style>
#app {
  font-family:
    "Helvetica Neue", Helvetica, "PingFang SC", "Hiragino Sans GB", Arial,
    sans-serif;
  -webkit-font-smoothing: antialiased;
  -moz-osx-font-smoothing: grayscale;
  color: #2c3e50;
  min-height: 100vh;
  background-color: #f5f7fa;
}

* {
  margin: 0;
  padding: 0;
  box-sizing: border-box;
}

a {
  text-decoration: none;
  color: inherit;
}

.el-button {
  transition: all 0.3s;
}

.el-button:hover {
  transform: translateY(-1px);
}

.el-card {
  border-radius: 12px;
}

.el-dialog {
  border-radius: 12px;
}

.el-input__inner {
  border-radius: 8px;
}

.el-select .el-input__inner {
  border-radius: 8px;
}

.el-pagination {
  justify-content: center;
}

/* 自定义滚动条 */
::-webkit-scrollbar {
  width: 8px;
  height: 8px;
}

::-webkit-scrollbar-track {
  background: #f1f1f1;
  border-radius: 4px;
}

::-webkit-scrollbar-thumb {
  background: #c1c1c1;
  border-radius: 4px;
}

::-webkit-scrollbar-thumb:hover {
  background: #a8a8a8;
}
</style>
