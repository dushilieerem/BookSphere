import request from "../index";

// 书籍接口
export interface Book {
  id: number;
  title: string;
  author: string;
  description?: string;
  coverUrl?: string;
  fileUrl: string;
  parseStatus: number; // 0:未解析 1:解析中 2:解析成功 3:解析失败
  pageCount?: number;
  fileSize?: number;
  createdAt: string;
  updatedAt: string;
}

// 书籍上传参数
export interface UploadBookParams {
  title: string;
  author: string;
  description?: string;
  file: File;
}

// 书籍API
export const bookApi = {
  // 获取书籍列表
  getBookList: (): Promise<Book[]> => {
    return request.get("/book/list") as Promise<Book[]>;
  },

  // 上传书籍文件
  uploadBookFile: (file: File) => {
    const formData = new FormData();
    formData.append("file", file);
    return request.post("/book/upload", formData, {
      headers: {
        "Content-Type": "multipart/form-data",
      },
    });
  },

  // 添加书籍信息
  addBook: (data: {
    title: string;
    author: string;
    fileUrl: string;
  }): Promise<void> => {
    return request.post("/book/add", data) as Promise<void>;
  },

  // 删除书籍
  deleteBook: (id: number): Promise<void> => {
    return request.delete(`/book/${id}`) as Promise<void>;
  },

  // 获取书籍详情
  getBookDetail: (id: number): Promise<Book> => {
    return request.get(`/book/${id}`) as Promise<Book>;
  },

  // 更新书籍信息
  updateBook: (id: number, data: Partial<Book>): Promise<void> => {
    return request.put(`/book/${id}`, data) as Promise<void>;
  },

  // 获取书籍解析进度
  getParseProgress: (id: number): Promise<number> => {
    return request.get(`/book/${id}/progress`) as Promise<number>;
  },

  // AI对话流式接口
  chatWithBook: (id: number, question: string) => {
    return request.get(`/book/${id}/chat/stream`, {
      params: { question },
      responseType: "stream",
    });
  },
};
