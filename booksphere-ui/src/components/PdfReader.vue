<template>
  <div class="pdf-reader-wrapper">
    <div class="toolbar">
      <div class="left-tools">
        <el-button-group>
          <el-button :disabled="pageNum <= 1" @click="pageNum--" icon="ArrowLeft">上一页</el-button>
          <el-button :disabled="pageNum >= pageTotal" @click="pageNum++">下一页 <el-icon class="el-icon--right"><ArrowRight /></el-icon></el-button>
        </el-button-group>
        <span class="page-info">
          {{ pageNum }} / {{ pageTotal }}
        </span>
      </div>

      <div class="right-tools">
        <el-button-group>
          <el-button @click="scale -= 0.1" icon="ZoomOut" :disabled="scale <= 0.5">缩小</el-button>
          <el-button @click="scale += 0.1" icon="ZoomIn" :disabled="scale >= 3">放大</el-button>
        </el-button-group>
        <span class="scale-info">{{ Math.round(scale * 100) }}%</span>
      </div>
    </div>

    <div class="pdf-container" v-loading="isLoading" element-loading-text="正在加载原著...">
      <vue-pdf-embed
        ref="pdfRef"
        :source="pdfUrl"
        :page="pageNum"
        :scale="scale"
        @loaded="handleLoaded"
        @rendered="handleRendered"
        class="vue-pdf-embed"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue';
import VuePdfEmbed from 'vue-pdf-embed';
import * as pdfjsLib from 'pdfjs-dist';
// 引入 Vite/Webpack 兼容的 worker (必须)
import pdfWorker from 'pdfjs-dist/build/pdf.worker?url';
import { ArrowLeft, ArrowRight, ZoomIn, ZoomOut } from '@element-plus/icons-vue';

pdfjsLib.GlobalWorkerOptions.workerSrc = pdfWorker;

const props = defineProps({
  pdfUrl: {
    type: String,
    required: true
  }
});

const pdfRef = ref(null);
const isLoading = ref(true);
const pageNum = ref(1);
const pageTotal = ref(0);
const scale = ref(1.2); // 默认放大 1.2 倍看得更清楚

// 监听 URL 变化，重置状态
watch(() => props.pdfUrl, () => {
  isLoading.value = true;
  pageNum.value = 1;
});

// PDF 元数据加载完成（获取总页数）
const handleLoaded = (document: any) => {
  pageTotal.value = document.numPages;
};

// 单页渲染完成
const handleRendered = () => {
  isLoading.value = false;
};
</script>

<style scoped>
.pdf-reader-wrapper {
  display: flex;
  flex-direction: column;
  height: 100%;
  background-color: #f0f2f5;
}

.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 10px 20px;
  background-color: #fff;
  border-bottom: 1px solid #dcdfe6;
  box-shadow: 0 2px 4px rgba(0,0,0,0.05);
  z-index: 10;
}

.page-info, .scale-info {
  margin-left: 15px;
  font-size: 14px;
  color: #606266;
  font-weight: bold;
}

.pdf-container {
  flex: 1;
  overflow: auto;
  padding: 20px;
  display: flex;
  justify-content: center;
  /* 隐藏滚动条让视觉更干净 */
  scrollbar-width: thin;
}

/* 给 PDF 页面加个漂亮的阴影，像真书一样 */
.vue-pdf-embed {
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.15);
  background-color: white;
  margin: 0 auto;
}
</style>