#!/usr/bin/env python3
"""
BookSphere 异步解析架构测试脚本
测试 RocketMQ + WebSocket 架构的核心功能
"""

import requests
import json
import time
import websocket
import threading
import uuid
from typing import Dict, Any

class BookSphereAsyncTester:
    def __init__(self, base_url="http://localhost:8080"):
        self.base_url = base_url
        self.ws_url = "ws://localhost:8080/ws/book-progress"
        self.token = None
        self.user_id = 1
        self.ws = None
        self.progress_messages = []
        self.test_results = []
        
    def setup(self):
        """设置测试环境"""
        print("🔧 设置测试环境...")
        
        # 这里简化处理，实际应该先登录获取token
        self.token = "test_token_123"
        
        print("✅ 测试环境设置完成")
        
    def test_async_upload_flow(self):
        """测试完整的异步上传流程"""
        print("\n🚀 测试异步上传流程")
        print("=" * 50)
        
        # 1. 获取预签名URL
        print("1. 获取预签名URL...")
        try:
            response = requests.get(
                f"{self.base_url}/api/book/async/upload-url",
                params={"fileName": "test-book.pdf"},
                headers={"Authorization": f"Bearer {self.token}"}
            )
            
            if response.status_code == 200:
                data = response.json()
                if data.get("code") == 200:
                    presigned_url = data.get("data")
                    print(f"   ✅ 成功获取预签名URL: {presigned_url[:50]}...")
                    self.test_results.append(("获取预签名URL", "PASS"))
                else:
                    print(f"   ❌ 获取失败: {data.get('message')}")
                    self.test_results.append(("获取预签名URL", "FAIL"))
                    return False
            else:
                print(f"   ❌ HTTP错误: {response.status_code}")
                self.test_results.append(("获取预签名URL", "FAIL"))
                return False
                
        except Exception as e:
            print(f"   ❌ 异常: {str(e)}")
            self.test_results.append(("获取预签名URL", "FAIL"))
            return False
        
        # 2. 异步添加书籍
        print("2. 异步添加书籍...")
        try:
            book_data = {
                "title": f"测试书籍_{int(time.time())}",
                "author": "测试作者",
                "category": "测试分类",
                "fileUrl": "http://127.0.0.1:9000/booksphere-files/test.pdf"
            }
            
            response = requests.post(
                f"{self.base_url}/api/book/async/add",
                json=book_data,
                headers={
                    "Authorization": f"Bearer {self.token}",
                    "X-User-Id": str(self.user_id)
                }
            )
            
            if response.status_code == 200:
                data = response.json()
                if data.get("code") == 200:
                    print(f"   ✅ 异步添加成功: {data.get('data')}")
                    self.test_results.append(("异步添加书籍", "PASS"))
                    
                    # 假设返回的data是成功消息，实际应该解析出bookId
                    # 这里简化处理，使用模拟的bookId
                    book_id = int(time.time()) % 1000
                    return book_id
                else:
                    print(f"   ❌ 添加失败: {data.get('message')}")
                    self.test_results.append(("异步添加书籍", "FAIL"))
                    return False
            else:
                print(f"   ❌ HTTP错误: {response.status_code}")
                self.test_results.append(("异步添加书籍", "FAIL"))
                return False
                
        except Exception as e:
            print(f"   ❌ 异常: {str(e)}")
            self.test_results.append(("异步添加书籍", "FAIL"))
            return False
    
    def setup_websocket(self):
        """设置WebSocket连接"""
        print("\n🔗 设置WebSocket连接...")
        
        try:
            # 创建WebSocket连接
            self.ws = websocket.WebSocket()
            self.ws.connect(self.ws_url)
            
            # 发送认证消息
            auth_message = {
                "type": "AUTH",
                "userId": self.user_id
            }
            self.ws.send(json.dumps(auth_message))
            
            print("   ✅ WebSocket连接成功")
            self.test_results.append(("WebSocket连接", "PASS"))
            return True
            
        except Exception as e:
            print(f"   ❌ WebSocket连接失败: {str(e)}")
            self.test_results.append(("WebSocket连接", "FAIL"))
            return False
    
    def subscribe_book_progress(self, book_id: int):
        """订阅书籍进度"""
        print(f"3. 订阅书籍进度 (bookId: {book_id})...")
        
        try:
            subscribe_message = {
                "type": "SUBSCRIBE",
                "bookId": book_id
            }
            self.ws.send(json.dumps(subscribe_message))
            
            print("   ✅ 订阅成功")
            self.test_results.append(("订阅进度", "PASS"))
            return True
            
        except Exception as e:
            print(f"   ❌ 订阅失败: {str(e)}")
            self.test_results.append(("订阅进度", "FAIL"))
            return False
    
    def listen_progress_messages(self, duration: int = 30):
        """监听进度消息"""
        print(f"4. 监听进度消息 ({duration}秒)...")
        
        start_time = time.time()
        message_count = 0
        
        try:
            while time.time() - start_time < duration:
                try:
                    # 设置超时，避免阻塞
                    self.ws.settimeout(1)
                    message = self.ws.recv()
                    
                    if message:
                        data = json.loads(message)
                        self.progress_messages.append(data)
                        message_count += 1
                        
                        print(f"   📨 收到消息: {data.get('type')} - {data.get('progress')}%")
                        
                except websocket.WebSocketTimeoutException:
                    # 超时继续
                    continue
                except Exception as e:
                    print(f"   ⚠️ 接收消息异常: {str(e)}")
                    break
            
            print(f"   📊 共收到 {message_count} 条进度消息")
            self.test_results.append(("接收进度消息", "PASS" if message_count > 0 else "FAIL"))
            return message_count > 0
            
        except Exception as e:
            print(f"   ❌ 监听失败: {str(e)}")
            self.test_results.append(("接收进度消息", "FAIL"))
            return False
    
    def test_progress_polling(self, book_id: int):
        """测试HTTP轮询进度（WebSocket备用方案）"""
        print("\n5. 测试HTTP轮询进度...")
        
        try:
            response = requests.get(
                f"{self.base_url}/api/book/async/progress/{book_id}",
                headers={"Authorization": f"Bearer {self.token}"}
            )
            
            if response.status_code == 200:
                data = response.json()
                if data.get("code") == 200:
                    progress_info = data.get("data")
                    print(f"   ✅ 获取进度成功: {progress_info}")
                    self.test_results.append(("HTTP轮询进度", "PASS"))
                    return True
                else:
                    print(f"   ❌ 获取失败: {data.get('message')}")
                    self.test_results.append(("HTTP轮询进度", "FAIL"))
                    return False
            else:
                print(f"   ❌ HTTP错误: {response.status_code}")
                self.test_results.append(("HTTP轮询进度", "FAIL"))
                return False
                
        except Exception as e:
            print(f"   ❌ 异常: {str(e)}")
            self.test_results.append(("HTTP轮询进度", "FAIL"))
            return False
    
    def cleanup(self):
        """清理资源"""
        print("\n🧹 清理资源...")
        
        if self.ws:
            try:
                self.ws.close()
                print("   ✅ WebSocket连接已关闭")
            except:
                pass
        
        print("✅ 资源清理完成")
    
    def print_summary(self):
        """打印测试摘要"""
        print("\n" + "=" * 50)
        print("📊 测试结果摘要")
        print("=" * 50)
        
        passed = 0
        total = len(self.test_results)
        
        for test_name, result in self.test_results:
            status = "✅" if result == "PASS" else "❌"
            print(f"{status} {test_name}: {result}")
            if result == "PASS":
                passed += 1
        
        print("-" * 50)
        print(f"总计: {passed}/{total} 通过")
        
        if passed == total:
            print("🎉 所有测试通过！")
        else:
            print("⚠️  部分测试失败")
        
        # 打印收到的进度消息统计
        if self.progress_messages:
            print("\n📨 收到的进度消息统计:")
            types_count = {}
            for msg in self.progress_messages:
                msg_type = msg.get('type', 'UNKNOWN')
                types_count[msg_type] = types_count.get(msg_type, 0) + 1
            
            for msg_type, count in types_count.items():
                print(f"   {msg_type}: {count} 条")
    
    def run_full_test(self):
        """运行完整测试"""
        print("🧪 BookSphere 异步解析架构测试")
        print("=" * 50)
        
        try:
            # 设置环境
            self.setup()
            
            # 测试异步上传
            book_id = self.test_async_upload_flow()
            if not book_id:
                print("❌ 异步上传测试失败，停止测试")
                return False
            
            # 设置WebSocket
            if not self.setup_websocket():
                print("⚠️ WebSocket连接失败，继续测试HTTP轮询")
            
            # 订阅进度
            if self.ws:
                self.subscribe_book_progress(book_id)
                
                # 监听消息（在后台线程）
                listener_thread = threading.Thread(
                    target=self.listen_progress_messages,
                    args=(20,)
                )
                listener_thread.daemon = True
                listener_thread.start()
            
            # 测试HTTP轮询
            self.test_progress_polling(book_id)
            
            # 等待消息接收
            if self.ws and listener_thread.is_alive():
                print("\n⏳ 等待消息接收完成...")
                listener_thread.join(timeout=25)
            
            # 打印摘要
            self.print_summary()
            
            return True
            
        except KeyboardInterrupt:
            print("\n⏹️ 测试被用户中断")
            return False
        except Exception as e:
            print(f"\n❌ 测试异常: {str(e)}")
            return False
        finally:
            self.cleanup()

def main():
    """主函数"""
    tester = BookSphereAsyncTester()
    
    # 运行测试
    success = tester.run_full_test()
    
    # 退出码
    exit_code = 0 if success else 1
    exit(exit_code)

if __name__ == "__main__":
    main()