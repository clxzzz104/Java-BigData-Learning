# 并发编程练习：银行窗口服务模拟

## 技术栈
- Java 8
- 线程池、CountDownLatch、CompletableFuture

## 功能
- 模拟多个窗口处理客户请求
- 使用线程池管理线程
- 使用CountDownLatch等待所有客户处理完成
- 使用CompletableFuture实现异步任务编排

## 如何运行
1. 进入项目目录
2. 使用Maven编译：`mvn compile`
3. 运行主类：`mvn exec:java -Dexec.mainClass="com.example.concurrency.BankSimulator"`

## 截图
![运行截图](screenshot.png)