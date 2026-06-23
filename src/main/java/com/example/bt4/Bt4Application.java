package com.example.bt4;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class Bt4Application {

    public static void main(String[] args) {
        SpringApplication.run(Bt4Application.class, args);
    }

    @Bean
    CommandLineRunner reportReminder() {
        return args -> System.out.println("BT4 là bài phân tích. Vui lòng mở README.md để xem báo cáo chi tiết bằng tiếng Việt.");
    }
}
