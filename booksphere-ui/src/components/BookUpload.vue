<script setup lang="ts">
import { ref } from "vue";
import axios from "axios";
import { ElMessage } from "element-plus";

const emit = defineEmits(["success"]);
const loading = ref(false);
const form = ref({ bookName: "", author: "" });
const selectedFile = ref<File | null>(null);
const fileInput = ref<HTMLInputElement | null>(null);

// 对应 Vite 代理路径
const API_BASE = "/api/book";

/**
 * 处理文件选择
 */
const onFileChange = (e: Event) => {
  const target = e.target as HTMLInputElement;
  if (target && target.files && target.files.length > 0) {
    selectedFile.value = target.files[0];
    // 如果还没填书名，自动填充文件名（去掉后缀）作为默认书名
    if (!form.value.bookName) {
      form.value.bookName = target.files[0].name.replace(/\.[^/.]+$/, "");
    }
  }
};

/**
 * 🌟 核心逻辑：后端中转上传
 */
const uploadAndSave = async () => {
  if (!form.value.bookName || !form.value.author || !selectedFile.value) {
    ElMessage.warning("请填写完整信息并选择 PDF 文件！");
    return;
  }
  
  loading.value = true;
  try {
    // 1. 构造 FormData
    const formData = new FormData();
    formData.append("file", selectedFile.value);

    // 2. 将文件发送给后端的 /upload 接口
    // 注意：这里不再需要请求 upload-url，直接一步到位
    const uploadRes = await axios.post(`${API_BASE}/upload`, formData, {
      headers: { "Content-Type": "multipart/form-data" }
    });

    if (uploadRes.data.code !== 200) {
      throw new Error(uploadRes.data.message || "文件服务器上传失败");
    }

    // 拿到后端存入 MinIO 后返回的持久化 URL
    const finalFileUrl = uploadRes.data.data;

    // 3. 将书籍信息（标题、作者、文件地址）保存到数据库
    await axios.post(`${API_BASE}/add`, {
      title: form.value.bookName,
      author: form.value.author,
      fileUrl: finalFileUrl,
    });

    ElMessage.success("书籍上传并解析中，请稍后刷新列表！");
    
    // 通知父组件刷新列表
    emit("success"); 
    
    // 重置表单
    resetForm();
    
  } catch (error: any) {
    console.error("上传明细错误:", error);
    ElMessage.error("上传失败: " + (error.response?.data?.message || error.message));
  } finally {
    loading.value = false;
  }
};

/**
 * 重置表单
 */
const resetForm = () => {
  form.value = { bookName: "", author: "" };
  selectedFile.value = null;
  if (fileInput.value) fileInput.value.value = "";
};
</script>

<template>
  <el-card class="upload-card">
    <template #header>
      <div class="card-header">
        <span class="header-title">✨ 添加新书到图书馆</span>
        <el-tag type="info" size="small">支持 PDF 格式</el-tag>
      </div>
    </template>
    
    <el-form :inline="true" :model="form" class="upload-form">
      <el-form-item label="书名">
        <el-input v-model="form.bookName" placeholder="请输入书名" clearable />
      </el-form-item>
      
      <el-form-item label="作者">
        <el-input v-model="form.author" placeholder="请输入作者" clearable />
      </el-form-item>
      
      <el-form-item label="选择文件">
        <input 
          type="file" 
          ref="fileInput" 
          @change="onFileChange" 
          accept="application/pdf"
          class="custom-file-input"
        />
      </el-form-item>
      
      <el-form-item>
        <el-button 
          type="primary" 
          @click="uploadAndSave" 
          :loading="loading"
          icon="Upload"
        >
          立即上传并入库
        </el-button>
      </el-form-item>
    </el-form>
  </el-card>
</template>

<style scoped>
.upload-card {
  margin-bottom: 20px;
  border-radius: 8px;
  box-shadow: 0 2px 12px 0 rgba(0,0,0,0.05);
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.header-title {
  font-weight: bold;
  color: #303133;
}

.upload-form {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.custom-file-input {
  font-size: 13px;
  color: #606266;
}

/* 装饰性：让上传按钮更有点击感 */
:deep(.el-button--primary) {
  transition: all 0.3s;
}
:deep(.el-button--primary:hover) {
  transform: translateY(-1px);
  box-shadow: 0 4px 8px rgba(64, 158, 255, 0.3);
}
</style>