package com.lidekai.smartpool.ai;

/**
 * 手动验证用：单独运行测试内的假模型服务（随机端口），打印地址，配合真实后端做端到端检查；
 * 不随应用启动，也不包含在交付代码中运行。
 * 用法：java -cp target/test-classes:target/classes:<依赖> com.lidekai.smartpool.ai.FakeModelMain
 */
public class FakeModelMain {
    public static void main(String[] args) throws Exception {
        FakeModelServer server = new FakeModelServer();
        System.out.println("FAKE_MODEL_BASE_URL=" + server.baseUrl());
        System.out.flush();
        Thread.sleep(Long.MAX_VALUE);
    }
}
