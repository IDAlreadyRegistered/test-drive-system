package com.shenglang.liu.testdrive;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class TestDriveApplication {
    /** 启动六模块应用装配，业务逻辑不放在入口类。 */
    public static void main(String[] args) {
        SpringApplication.run(TestDriveApplication.class, args);
    }
}
