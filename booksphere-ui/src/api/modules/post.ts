import request from "../index";

// 书评/动态接口
export interface Post {
  id: number;
  userId: number;
  bookId?: number;
  title: string;
  content: string;
  isAiAssisted: number; // 0:非AI辅助 1:AI辅助
  likeCount: number;
  commentCount: number;
  createdAt: string;
  updatedAt: string;
}

// 书评VO接口
export interface PostVO extends Post {
  username: string;
  avatar?: string;
  bookTitle?: string;
  bookCover?: string;
  bookAuthor?: string;
}

// AI预览参数
export interface AIPreviewParams {
  bookTitle: string;
  draft: string;
  style: string;
}

// 书评API
export const postApi = {
  // 获取书评列表
  getPostList: (params: { page?: number; size?: number }) => {
    return request.get("/post/list", { params });
  },

  // 发布书评
  createPost: (data: { title: string; content: string; bookId?: number }) => {
    return request.post("/post/add", data);
  },

  // 获取AI预览
  getAIPreview: (params: AIPreviewParams) => {
    return request.get("/post/ai-preview", { params });
  },

  // 获取书评详情
  getPostDetail: (id: number) => {
    return request.get(`/post/${id}`);
  },

  // 更新书评
  updatePost: (id: number, data: Partial<Post>) => {
    return request.put(`/post/${id}`, data);
  },

  // 删除书评
  deletePost: (id: number) => {
    return request.delete(`/post/${id}`);
  },

  // 获取用户的书评列表
  getUserPosts: (userId: number, params: { page?: number; size?: number }) => {
    return request.get(`/post/user/${userId}`, { params });
  },

  // 获取书籍相关的书评
  getBookPosts: (
    bookId: number,
    params: { page?: number; size?: number },
  ): Promise<PostVO[]> => {
    return request.get(`/post/book/${bookId}`, { params }) as Promise<PostVO[]>;
  },
};
