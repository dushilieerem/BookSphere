<script setup lang="ts">
import { ref, nextTick } from "vue";
import { marked } from "marked";

// 定义书籍接口
interface Book {
  id: number | null;
  title: string;
  fileUrl: string;
}

const props = defineProps<{
  modelValue: boolean;
  book: Book;
}>();

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void;
  (e: 'open-reader', page: string): void;
}>();

const chatInput = ref("");
const chatMessages = ref<{ role: string; content: string }[]>([]);
const isStreaming = ref(false);
const chatHistoryBox = ref<HTMLElement | null>(null);

const sendQuestion = async () => {
  if (!chatInput.value || isStreaming.value || !props.book.id) return;
  
  const question = chatInput.value;
  // 1. 推送用户问题
  chatMessages.value.push({ role: "user", content: question });
  chatInput.value = "";
  
  // 2. 预先推送一个空的助手消息，并记录它的索引位置
  const aiMessageIndex = chatMessages.value.push({ role: "assistant", content: "" }) - 1;
  isStreaming.value = true;
  
  // 3. 建立连接（使用 Vite 代理路径）
  const url = `/api/book/${props.book.id}/chat/stream?question=${encodeURIComponent(question)}`;
  const eventSource = new EventSource(url);

  // 🌟 使用 addEventListener 代替 onmessage，兼容性更好
  eventSource.addEventListener('message', (event) => {
    console.log("收到数据块:", event.data); // 调试用

    let chunk = event.data;
    
    // 兼容处理：有些 AI 框架返回的数据块会包裹在双引号中
    if (chunk.startsWith('"') && chunk.endsWith('"')) {
      chunk = chunk.substring(1, chunk.length - 1);
    }
    
    // 还原后端转义的换行符
    const cleanChunk = chunk.replace(/\\n/g, "\n");

    // 🌟 核心修复：通过索引直接修改数组内的响应式对象
    chatMessages.value[aiMessageIndex].content += cleanChunk;

    // 异步滚动到底部
    nextTick(() => {
      if (chatHistoryBox.value) {
        chatHistoryBox.value.scrollTop = chatHistoryBox.value.scrollHeight;
      }
    });
  });

  // 监听错误或结束
  eventSource.addEventListener('error', (err) => {
    console.error("SSE 链接已关闭或发生错误", err);
    eventSource.close();
    isStreaming.value = false;
  });
};

// 正则提取页码标签 [P.12]
const extractPages = (content: string) => {
  const reg = /\[P\.(\d+)\]/g;
  const pages = new Set<string>();
  let match;
  while ((match = reg.exec(content)) !== null) {
    pages.add(match[1]);
  }
  return Array.from(pages);
};

// 渲染 Markdown
const renderMd = (content: string) => {
  if (!content) return "";
  // 确保 marked 返回的是字符串
  return marked.parse(content) as string;
};
</script>

<template>
  <el-dialog 
    :model-value="modelValue" 
    @update:model-value="(v: boolean) => emit('update:modelValue', v)" 
    :title="'🤖 与 《' + book.title + '》 对话'" 
    width="750px"
    destroy-on-close
  >
    <div class="chat-wrapper">
      <div class="chat-history" ref="chatHistoryBox">
        <div v-for="(msg, index) in chatMessages" :key="index" :class="['chat-bubble', msg.role]">
          <div class="message-container">
            <div class="role-icon">{{ msg.role === 'user' ? '👤' : '🤖' }}</div>
            <div class="message-content">
              <div class="text" v-html="renderMd(msg.content)"></div>
              
              <div v-if="msg.role === 'assistant' && extractPages(msg.content).length > 0" class="citation-area">
                <span class="citation-label">参考自：</span>
                <el-button 
                  v-for="p in extractPages(msg.content)" 
                  :key="p" 
                  size="small" 
                  type="info" 
                  plain 
                  round
                  class="page-tag"
                  @click="emit('open-reader', p)"
                >
                  第 {{ p }} 页
                </el-button>
              </div>
            </div>
          </div>
        </div>
        <div v-if="isStreaming && chatMessages[chatMessages.length-1].content === ''" class="chat-bubble assistant">
           <div class="message-container">
             <div class="role-icon">🤖</div>
             <div class="message-content">
               <div class="text typing">正在翻阅书籍并思考...</div>
             </div>
           </div>
        </div>
      </div>

      <div class="input-area">
        <el-input 
          v-model="chatInput" 
          @keyup.enter="sendQuestion" 
          placeholder="基于书本内容提问，AI 会为你标注页码来源..."
          :disabled="isStreaming"
        >
          <template #append>
            <el-button @click="sendQuestion" :loading="isStreaming">发送</el-button>
          </template>
        </el-input>
      </div>
    </div>
  </el-dialog>
</template>

<style scoped>
.chat-wrapper {
  display: flex;
  flex-direction: column;
  height: 550px;
}

.chat-history {
  flex: 1;
  overflow-y: auto;
  padding: 20px;
  background: #fdfdfd;
  border-radius: 8px;
  border: 1px solid #ebeef5;
  margin-bottom: 15px;
}

.chat-bubble {
  margin-bottom: 24px;
  display: flex;
}

.chat-bubble.user {
  justify-content: flex-end;
}

.message-container {
  display: flex;
  max-width: 85%;
  align-items: flex-start;
}

.chat-bubble.user .message-container {
  flex-direction: row-reverse;
}

.role-icon {
  width: 34px;
  height: 34px;
  background: #fff;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 2px 8px rgba(0,0,0,0.1);
  margin: 0 10px;
  font-size: 18px;
}

.message-content {
  display: flex;
  flex-direction: column;
}

.chat-bubble.user .message-content {
  align-items: flex-end;
}

.text {
  padding: 10px 15px;
  border-radius: 12px;
  font-size: 14.5px;
  line-height: 1.6;
}

.user .text {
  background: #409eff;
  color: #fff;
  border-top-right-radius: 2px;
}

.assistant .text {
  background: #f4f4f5;
  color: #303133;
  border-top-left-radius: 2px;
  border: 1px solid #e4e7ed;
}

.citation-area {
  margin-top: 8px;
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  align-items: center;
}

.citation-label {
  font-size: 12px;
  color: #909399;
}

.page-tag {
  cursor: pointer;
  transition: all 0.2s;
}

.page-tag:hover {
  transform: translateY(-2px);
  color: #409eff;
}

.typing {
  color: #909399;
  font-style: italic;
  animation: breathe 2s infinite;
}

@keyframes breathe {
  0% { opacity: 0.5; }
  50% { opacity: 1; }
  100% { opacity: 0.5; }
}

.input-area {
  padding-top: 5px;
}
</style>